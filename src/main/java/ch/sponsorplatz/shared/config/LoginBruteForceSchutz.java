package ch.sponsorplatz.shared.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Account-basierter Brute-Force-Schutz für Login-Versuche.
 *
 * <p>Passwort- und Zweitfaktor-Versuche werden getrennt pro Konto gezählt.
 * Die Zähler liegen im Speicher und werden beim Neustart aufgehoben.</p>
 */
public class LoginBruteForceSchutz {

    private static final Logger log = LoggerFactory.getLogger(LoginBruteForceSchutz.class);

    static final int MAX_VERSUCHE = 5;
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
        int versuche = konto.inkrement(jetzt);

        if (versuche >= MAX_VERSUCHE) {
            konto.sperreBis(jetzt.plus(SPERRZEIT), jetzt);
            log.warn("Brute-Force-Sperre nach {} Fehlversuchen für {} Minuten aktiviert",
                    versuche, SPERRZEIT.toMinutes());
        }
        return versuche;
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

        zaehler.remove(schluessel, konto);
        return 0;
    }

    public void erfolgreichenLoginRegistrieren(String email) {
        zaehler.remove(schluessel(email, AnmeldeSchritt.PASSWORT));
    }

    public void erfolgreichenZweitenFaktorRegistrieren(String email) {
        zaehler.remove(schluessel(email, AnmeldeSchritt.ZWEITER_FAKTOR));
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
            if (konto.getSperreBis() != null && jetzt.isBefore(konto.getSperreBis())) {
                return false;
            }
            return konto.getLastUpdate().isBefore(idleGrenze);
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
        private final AtomicInteger anzahl = new AtomicInteger();
        private volatile Instant sperreBis;
        private volatile Instant lastUpdate = Instant.now();

        int inkrement(Instant jetzt) {
            lastUpdate = jetzt;
            return anzahl.incrementAndGet();
        }

        int getAnzahl() {
            return anzahl.get();
        }

        void sperreBis(Instant bis, Instant jetzt) {
            sperreBis = bis;
            lastUpdate = jetzt;
        }

        Instant getSperreBis() {
            return sperreBis;
        }

        Instant getLastUpdate() {
            return lastUpdate;
        }
    }
}
