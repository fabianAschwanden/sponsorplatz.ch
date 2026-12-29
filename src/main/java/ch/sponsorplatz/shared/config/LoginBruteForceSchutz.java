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

/**
 * Zählt fehlgeschlagene Anmeldeschritte je Konto und schützt vor Brute-Force-Angriffen.
 *
 * <p>Passwort- und Zweitfaktor-Versuche haben getrennte Zähler. Die Werte liegen
 * im Arbeitsspeicher und werden beim Neustart aufgehoben. Für den Zweitfaktor
 * reserviert jede laufende Codeprüfung atomar einen Versuch, bevor der Code
 * geprüft wird.</p>
 *
 * <p>Ein erfolgreicher Passwortschritt setzt nur den Passwortzähler zurück.
 * Ein erfolgreicher Zweitfaktor setzt dessen Zähler zurück, aber keine aktive
 * Sperre. Eine Sperre endet nach 15 Minuten, durch den Admin-Reset oder beim
 * Ablauf ihrer Frist.</p>
 *
 * <p>Einträge ohne aktive Sperre werden entfernt, wenn sie seit 15 Minuten
 * ungenutzt sind. Die geplante Bereinigung läuft alle 30 Minuten und begrenzt
 * so den Speicherbedarf auch bei Versuchen mit nicht registrierten Adressen.</p>
 */
public class LoginBruteForceSchutz {

    private static final Logger log = LoggerFactory.getLogger(LoginBruteForceSchutz.class);

    /** Maximale Anzahl zulässiger Prüfungen, bevor weitere Codes abgelehnt werden. */
    static final int MAX_VERSUCHE = 5;

    /** Dauer der temporären Sperre. */
    static final Duration SPERRZEIT = Duration.ofMinutes(15);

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

    public int fehlversuchZweiterFaktorRegistrieren(String email) {
        return registriereFehlversuch(email, AnmeldeSchritt.ZWEITER_FAKTOR);
    }

    private int registriereFehlversuch(String email, AnmeldeSchritt schritt) {
        Sperrschluessel schluessel = schluessel(email, schritt);
        Instant jetzt = uhr.instant();
        LoginVersuchZaehler konto = zaehler.computeIfAbsent(schluessel, k -> new LoginVersuchZaehler());
        int versuche = konto.fehlversuchRegistrieren(jetzt, MAX_VERSUCHE, SPERRZEIT);
        if (versuche == MAX_VERSUCHE) {
            log.warn("Brute-Force-Sperre nach {} Fehlversuchen für {} Minuten aktiviert",
                    versuche, SPERRZEIT.toMinutes());
        }
        return versuche;
    }

    public Optional<ZweiterFaktorVersuch> zweitenFaktorVersuchReservieren(String email) {
        Sperrschluessel schluessel = schluessel(email, AnmeldeSchritt.ZWEITER_FAKTOR);
        LoginVersuchZaehler konto = zaehler.computeIfAbsent(schluessel, k -> new LoginVersuchZaehler());
        Reservierung reservierung = konto.reserviere(uhr.instant(), MAX_VERSUCHE);
        return reservierung == null ? Optional.empty()
                : Optional.of(new ZweiterFaktorVersuch(
                        konto, reservierung.generation(), reservierung.versuchNummer()));
    }

    public void zweitenFaktorVersuchAbbrechen(ZweiterFaktorVersuch versuch) {
        if (versuch.abgeschlossen.compareAndSet(false, true)) {
            versuch.konto.versuchAbbrechen(versuch.generation, uhr.instant());
        }
    }

    public int zweitenFaktorFehlversuchAbschliessen(ZweiterFaktorVersuch versuch) {
        if (!versuch.abgeschlossen.compareAndSet(false, true)) {
            return 0;
        }
        int anzahl = versuch.konto.fehlversuchAbschliessen(
                versuch.generation, uhr.instant(), MAX_VERSUCHE, SPERRZEIT);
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
        return versuch.konto.erfolgAbschliessen(versuch.generation, uhr.instant());
    }

    public static final class ZweiterFaktorVersuch {
        private final LoginVersuchZaehler konto;
        private final long generation;
        private final int versuchNummer;
        private final AtomicBoolean abgeschlossen = new AtomicBoolean();

        private ZweiterFaktorVersuch(LoginVersuchZaehler konto, long generation, int versuchNummer) {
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
        LoginVersuchZaehler konto = zaehler.get(schluessel);
        if (konto == null) {
            return 0;
        }

        Instant jetzt = uhr.instant();
        Instant sperreEnde = konto.getSperreBis();
        if (sperreEnde == null) {
            return 0;
        }
        if (jetzt.isBefore(sperreEnde)) {
            return Duration.between(jetzt, sperreEnde).getSeconds();
        }

        konto.zuruecksetzen();
        zaehler.remove(schluessel, konto);
        return 0;
    }

    public void erfolgreichenLoginRegistrieren(String email) {
        zuruecksetzen(schluessel(email, AnmeldeSchritt.PASSWORT));
    }

    public void erfolgreichenZweitenFaktorRegistrieren(String email) {
        zuruecksetzen(schluessel(email, AnmeldeSchritt.ZWEITER_FAKTOR));
    }

    private void zuruecksetzen(Sperrschluessel schluessel) {
        LoginVersuchZaehler konto = zaehler.get(schluessel);
        if (konto != null) {
            konto.zuruecksetzen();
        }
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

    public int bereinigen() {
        return bereinigen(uhr.instant());
    }

    int bereinigen(Instant jetzt) {
        Instant idleGrenze = jetzt.minus(SPERRZEIT);
        int vorher = zaehler.size();
        zaehler.entrySet().removeIf(e -> {
            LoginVersuchZaehler konto = e.getValue();
            Instant sperreBis = konto.getSperreBis();
            if (sperreBis != null && jetzt.isBefore(sperreBis)) {
                return false;
            }
            if (!konto.getLastUpdate().isBefore(idleGrenze)) {
                return false;
            }
            konto.zuruecksetzen();
            return true;
        });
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
        return new Sperrschluessel(email.toLowerCase().trim(), schritt);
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

        synchronized Instant getLastUpdate() {
            return lastUpdate;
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
