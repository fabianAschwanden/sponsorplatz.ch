package ch.sponsorplatz.shared.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Verwaltet Passwort- und Zweitfaktorversuche je Konto.
 *
 * <p>Passwort-Versuche werden reserviert wie Codes. Die Werte liegen im
 * Arbeitsspeicher und werden beim Neustart aufgehoben.</p>
 *
 * <p>Eine Sperre endet nach 15 Minuten, durch den Admin-Reset oder beim
 * Ablauf ihrer Frist.</p>
 *
 * <p>Ein Eintrag bleibt nur bestehen, solange er einen Fehlversuch, eine offene
 * Prüfung oder eine Sperre enthält. Einträge ohne aktive Sperre entfernt zudem die
 * geplante Bereinigung (alle 30 Minuten), wenn sie seit 15 Minuten ungenutzt sind.
 * Adressen, die länger sind als die Spalte {@code app_user.email}, können zu keinem
 * Konto gehören und teilen sich einen Eintrag.</p>
 */
public class LoginBruteForceSchutz {

    private static final Logger log = LoggerFactory.getLogger(LoginBruteForceSchutz.class);

    /** Maximale Anzahl zulässiger Prüfungen, bevor weitere Codes abgelehnt werden. */
    static final int MAX_VERSUCHE = 5;

    /** Dauer der temporären Sperre. */
    public static final Duration SPERRZEIT = Duration.ofMinutes(15);

    /** Spaltenlänge von {@code app_user.email}. */
    static final int MAX_ADRESSLAENGE = 255;

    /** Leerzeichen kommen in bereinigten Adressen am Rand nie vor, darum keine Verwechslung. */
    private static final String UEBERLANGE_ADRESSE = " ";

    private final ConcurrentHashMap<Sperrschluessel, LoginVersuchZaehler> zaehler =
            new ConcurrentHashMap<>();
    private final Clock uhr;

    public LoginBruteForceSchutz() {
        this(Clock.systemUTC());
    }

    LoginBruteForceSchutz(Clock uhr) {
        this.uhr = uhr;
    }

    public void fehlversuchRegistrieren(String email) {
        registriereFehlversuch(email, AnmeldeSchritt.PASSWORT);
    }

    private int registriereFehlversuch(String email, AnmeldeSchritt schritt) {
        Sperrschluessel schluessel = schluessel(email, schritt);
        Instant jetzt = uhr.instant();
        int[] resultat = new int[1];
        zaehler.compute(schluessel, (key, zustand) -> {
            LoginVersuchZaehler konto = zustand == null ? new LoginVersuchZaehler() : zustand;
            resultat[0] = konto.fehlversuchRegistrieren(jetzt, MAX_VERSUCHE, SPERRZEIT);
            return konto;
        });
        int versuche = resultat[0];
        if (versuche == MAX_VERSUCHE) {
            log.warn("Brute-Force-Sperre nach {} Fehlversuchen für {} Minuten aktiviert",
                    versuche, SPERRZEIT.toMinutes());
        }
        return versuche;
    }

    public Optional<PasswortVersuch> passwortVersuchReservieren(String email) {
        return versuchReservieren(email, AnmeldeSchritt.PASSWORT)
                .map(versuch -> new PasswortVersuch(
                        versuch.schluessel, versuch.konto, versuch.generation));
    }

    private Optional<ReservierterVersuch> versuchReservieren(String email, AnmeldeSchritt schritt) {
        Sperrschluessel schluessel = schluessel(email, schritt);
        Instant jetzt = uhr.instant();
        ReservierterVersuch[] reservierung = new ReservierterVersuch[1];
        zaehler.compute(schluessel, (key, zustand) -> {
            LoginVersuchZaehler konto = zustand == null ? new LoginVersuchZaehler() : zustand;
            Reservierung versuch = konto.reserviere(jetzt, MAX_VERSUCHE);
            if (versuch != null) {
                reservierung[0] = new ReservierterVersuch(
                        schluessel, konto, versuch.generation(), versuch.versuchNummer());
            }
            return konto;
        });
        return Optional.ofNullable(reservierung[0]);
    }

    public void passwortVersuchAbbrechen(PasswortVersuch versuch) {
        synchronized (versuch) {
            if (versuch.abgeschlossen) {
                return;
            }
            versuch.abgeschlossen = true;
            mitAktuellemZaehler(versuch.schluessel, versuch.konto,
                    konto -> {
                        konto.versuchAbbrechen(versuch.generation, uhr.instant());
                        return null;
                    });
        }
    }

    public int passwortFehlversuchAbschliessen(PasswortVersuch versuch) {
        synchronized (versuch) {
            if (versuch.abgeschlossen) {
                return 0;
            }
            versuch.abgeschlossen = true;
            Integer registrierteVersuche = mitAktuellemZaehler(versuch.schluessel, versuch.konto,
                    konto -> konto.fehlversuchAbschliessen(
                            versuch.generation, uhr.instant(), MAX_VERSUCHE, SPERRZEIT));
            int anzahl = registrierteVersuche == null ? 0 : registrierteVersuche;
            if (anzahl == MAX_VERSUCHE) {
                log.warn("Brute-Force-Sperre nach {} Fehlversuchen für {} Minuten aktiviert",
                        anzahl, SPERRZEIT.toMinutes());
            }
            return anzahl;
        }
    }

    public boolean passwortErfolgAbschliessen(PasswortVersuch versuch) {
        synchronized (versuch) {
            if (versuch.abgeschlossen) {
                return versuch.erfolgreich;
            }
            versuch.abgeschlossen = true;
            versuch.erfolgreich = Boolean.TRUE.equals(mitAktuellemZaehler(versuch.schluessel, versuch.konto,
                    konto -> konto.erfolgAbschliessen(versuch.generation, uhr.instant())));
            return versuch.erfolgreich;
        }
    }

    public static final class PasswortVersuch {
        private final LoginVersuchZaehler konto;
        private final Sperrschluessel schluessel;
        private final long generation;
        private boolean abgeschlossen;
        private boolean erfolgreich;

        private PasswortVersuch(Sperrschluessel schluessel, LoginVersuchZaehler konto, long generation) {
            this.schluessel = schluessel;
            this.konto = konto;
            this.generation = generation;
        }
    }

    public Optional<ZweiterFaktorVersuch> zweitenFaktorVersuchReservieren(String email) {
        return versuchReservieren(email, AnmeldeSchritt.ZWEITER_FAKTOR)
                .map(versuch -> new ZweiterFaktorVersuch(
                        versuch.schluessel,
                        versuch.konto, versuch.generation, versuch.versuchNummer));
    }

    private record ReservierterVersuch(
            Sperrschluessel schluessel, LoginVersuchZaehler konto, long generation, int versuchNummer) {
    }

    private <T> T mitAktuellemZaehler(Sperrschluessel schluessel, LoginVersuchZaehler erwartet,
                                      java.util.function.Function<LoginVersuchZaehler, T> operation) {
        AtomicReference<T> resultat = new AtomicReference<>();
        zaehler.computeIfPresent(schluessel, (key, aktuell) -> {
            if (aktuell == erwartet) {
                resultat.set(operation.apply(aktuell));
            }
            return aktuell.istLeer() ? null : aktuell;
        });
        return resultat.get();
    }

    public void zweitenFaktorVersuchAbbrechen(ZweiterFaktorVersuch versuch) {
        if (versuch.abgeschlossen.compareAndSet(false, true)) {
            mitAktuellemZaehler(versuch.schluessel, versuch.konto,
                    konto -> {
                        konto.versuchAbbrechen(versuch.generation, uhr.instant());
                        return null;
                    });
        }
    }

    public int zweitenFaktorFehlversuchAbschliessen(ZweiterFaktorVersuch versuch) {
        if (!versuch.abgeschlossen.compareAndSet(false, true)) {
            return 0;
        }
        Integer registrierteVersuche = mitAktuellemZaehler(versuch.schluessel, versuch.konto,
                konto -> konto.fehlversuchAbschliessen(
                        versuch.generation, uhr.instant(), MAX_VERSUCHE, SPERRZEIT));
        int anzahl = registrierteVersuche == null ? 0 : registrierteVersuche;
        if (anzahl == MAX_VERSUCHE) {
            log.warn("Brute-Force-Sperre nach {} Fehlversuchen für {} Minuten aktiviert",
                    anzahl, SPERRZEIT.toMinutes());
        }
        return anzahl;
    }

    public boolean zweitenFaktorErfolgAbschliessen(ZweiterFaktorVersuch versuch) {
        if (!versuch.abgeschlossen.compareAndSet(false, true)) {
            return false;
        }
        return Boolean.TRUE.equals(mitAktuellemZaehler(versuch.schluessel, versuch.konto,
                konto -> konto.erfolgAbschliessen(versuch.generation, uhr.instant())));
    }

    public static final class ZweiterFaktorVersuch {
        private final Sperrschluessel schluessel;
        private final LoginVersuchZaehler konto;
        private final long generation;
        private final int versuchNummer;
        private final AtomicBoolean abgeschlossen = new AtomicBoolean();

        private ZweiterFaktorVersuch(Sperrschluessel schluessel, LoginVersuchZaehler konto,
                                    long generation, int versuchNummer) {
            this.schluessel = schluessel;
            this.konto = konto;
            this.generation = generation;
            this.versuchNummer = versuchNummer;
        }

        public int versuchNummer() {
            return versuchNummer;
        }
    }

    private record Reservierung(long generation, int versuchNummer) {
    }

    public long istGesperrt(String email) {
        return istGesperrt(email, AnmeldeSchritt.PASSWORT);
    }

    public long istZweiterFaktorGesperrt(String email) {
        return istGesperrt(email, AnmeldeSchritt.ZWEITER_FAKTOR);
    }

    private long istGesperrt(String email, AnmeldeSchritt schritt) {
        Sperrschluessel schluessel = schluessel(email, schritt);
        Instant jetzt = uhr.instant();
        long[] verbleibend = new long[1];
        zaehler.computeIfPresent(schluessel, (key, konto) -> {
            long sekunden = konto.verbleibendeSperrsekunden(jetzt);
            if (sekunden < 0) {
                return null;
            }
            verbleibend[0] = sekunden;
            return konto;
        });
        return verbleibend[0];
    }

    public void erfolgreichenLoginRegistrieren(String email) {
        zuruecksetzen(schluessel(email, AnmeldeSchritt.PASSWORT));
    }

    public void erfolgreichenZweitenFaktorRegistrieren(String email) {
        zuruecksetzen(schluessel(email, AnmeldeSchritt.ZWEITER_FAKTOR));
    }

    private void zuruecksetzen(Sperrschluessel schluessel) {
        zaehler.computeIfPresent(schluessel, (key, konto) -> {
            konto.zuruecksetzen();
            return null;
        });
    }

    public int verbleibendeVersuche(String email) {
        return verbleibendeVersuche(email, AnmeldeSchritt.PASSWORT);
    }

    public int verbleibendeZweiterFaktorVersuche(String email) {
        return verbleibendeVersuche(email, AnmeldeSchritt.ZWEITER_FAKTOR);
    }

    private int verbleibendeVersuche(String email, AnmeldeSchritt schritt) {
        LoginVersuchZaehler konto = zaehler.get(schluessel(email, schritt));
        if (konto == null) {
            return MAX_VERSUCHE;
        }
        return Math.max(0, MAX_VERSUCHE - konto.getAnzahl());
    }

    /** Zählt alle Einträge, auch die mit offener Prüfung. */
    int anzahlEintraege() {
        return zaehler.size();
    }

    public int bereinigen() {
        return bereinigen(uhr.instant());
    }

    int bereinigen(Instant jetzt) {
        Instant idleGrenze = jetzt.minus(SPERRZEIT);
        int vorher = zaehler.size();
        zaehler.forEach((schluessel, konto) -> zaehler.computeIfPresent(schluessel, (key, aktuell) -> {
            if (aktuell != konto || !aktuell.istIdle(jetzt, idleGrenze)) {
                return aktuell;
            }
            aktuell.zuruecksetzen();
            return null;
        }));
        return vorher - zaehler.size();
    }

    @Scheduled(fixedDelay = 30, timeUnit = java.util.concurrent.TimeUnit.MINUTES)
    public void geplanteBereinigung() {
        int entfernt = bereinigen();
        if (entfernt > 0) {
            log.debug("Brute-Force-Cleanup: {} stale Einträge entfernt (jetzt {} aktiv)",
                    entfernt, zaehler.size());
        }
    }

    private Sperrschluessel schluessel(String email, AnmeldeSchritt schritt) {
        String adresse = email.toLowerCase().trim();
        return new Sperrschluessel(
                adresse.length() > MAX_ADRESSLAENGE ? UEBERLANGE_ADRESSE : adresse, schritt);
    }

    private enum AnmeldeSchritt {
        PASSWORT,
        ZWEITER_FAKTOR
    }

    private record Sperrschluessel(String email, AnmeldeSchritt schritt) {
    }

    static class LoginVersuchZaehler {
        private int anzahl;
        private int offeneVersuche;
        private Instant sperreBis;
        private Instant lastUpdate = Instant.now();
        private long generation;

        synchronized int fehlversuchRegistrieren(Instant jetzt, int maximum, Duration sperrzeit) {
            lastUpdate = jetzt;
            anzahl++;
            if (anzahl >= maximum) {
                sperreBis = jetzt.plus(sperrzeit);
            }
            return anzahl;
        }

        synchronized Reservierung reserviere(Instant jetzt, int maximum) {
            abgelaufeneSperreZuruecksetzen(jetzt);
            if (sperreBis != null || anzahl + offeneVersuche >= maximum) {
                return null;
            }
            offeneVersuche++;
            lastUpdate = jetzt;
            return new Reservierung(generation, anzahl + offeneVersuche);
        }

        synchronized int fehlversuchAbschliessen(long erwarteteGeneration, Instant jetzt,
                                                 int maximum, Duration sperrzeit) {
            abgelaufeneSperreZuruecksetzen(jetzt);
            if (erwarteteGeneration != generation || offeneVersuche == 0) {
                return anzahl;
            }
            offeneVersuche--;
            lastUpdate = jetzt;
            if (sperreBis != null && jetzt.isBefore(sperreBis)) {
                return anzahl;
            }
            anzahl++;
            if (anzahl >= maximum && sperreBis == null) {
                sperreBis = jetzt.plus(sperrzeit);
            }
            return anzahl;
        }

        synchronized boolean erfolgAbschliessen(long erwarteteGeneration, Instant jetzt) {
            if (erwarteteGeneration != generation || offeneVersuche == 0) {
                return false;
            }
            offeneVersuche--;
            lastUpdate = jetzt;
            if (sperreBis != null && jetzt.isBefore(sperreBis)) {
                return false;
            }
            anzahl = 0;
            return true;
        }

        synchronized void versuchAbbrechen(long erwarteteGeneration, Instant jetzt) {
            if (erwarteteGeneration == generation && offeneVersuche > 0) {
                offeneVersuche--;
                lastUpdate = jetzt;
            }
        }

        synchronized int getAnzahl() {
            return anzahl;
        }

        synchronized Instant getSperreBis() {
            return sperreBis;
        }

        synchronized long verbleibendeSperrsekunden(Instant jetzt) {
            if (sperreBis == null) {
                return 0;
            }
            if (!jetzt.isBefore(sperreBis)) {
                zuruecksetzen();
                return -1;
            }
            return Duration.between(jetzt, sperreBis).getSeconds();
        }

        synchronized boolean istLeer() {
            return anzahl == 0 && offeneVersuche == 0 && sperreBis == null;
        }

        synchronized boolean istIdle(Instant jetzt, Instant idleGrenze) {
            if (sperreBis != null && jetzt.isBefore(sperreBis)) {
                return false;
            }
            return offeneVersuche == 0 && lastUpdate.isBefore(idleGrenze);
        }

        synchronized void zuruecksetzen() {
            anzahl = 0;
            offeneVersuche = 0;
            sperreBis = null;
            generation++;
        }

        private void abgelaufeneSperreZuruecksetzen(Instant jetzt) {
            if (sperreBis != null && !jetzt.isBefore(sperreBis)) {
                zuruecksetzen();
            }
        }
    }
}
