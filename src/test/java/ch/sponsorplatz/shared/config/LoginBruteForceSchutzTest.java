package ch.sponsorplatz.shared.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class LoginBruteForceSchutzTest {

    private LoginBruteForceSchutz schutz;

    @BeforeEach
    void setUp() {
        schutz = new LoginBruteForceSchutz();
    }

    @Test
    @DisplayName("BF-01: Nicht gesperrt bei weniger als MAX_VERSUCHE Fehlversuchen")
    void nichtGesperrtUnterLimit() {
        for (int i = 0; i < LoginBruteForceSchutz.MAX_VERSUCHE - 1; i++) {
            schutz.fehlversuchRegistrieren("test@sp.ch");
        }
        assertThat(schutz.istGesperrt("test@sp.ch")).isEqualTo(0);
    }

    @Test
    @DisplayName("BF-02: Gesperrt nach MAX_VERSUCHE Fehlversuchen")
    void gesperrtNachLimit() {
        for (int i = 0; i < LoginBruteForceSchutz.MAX_VERSUCHE; i++) {
            schutz.fehlversuchRegistrieren("test@sp.ch");
        }
        assertThat(schutz.istGesperrt("test@sp.ch")).isGreaterThan(0);
    }

    @Test
    @DisplayName("BF-03: Erfolgreicher Login setzt Zähler zurück")
    void erfolgreichResettet() {
        for (int i = 0; i < LoginBruteForceSchutz.MAX_VERSUCHE - 1; i++) {
            schutz.fehlversuchRegistrieren("test@sp.ch");
        }
        schutz.erfolgreichenLoginRegistrieren("test@sp.ch");

        assertThat(schutz.istGesperrt("test@sp.ch")).isEqualTo(0);
        assertThat(schutz.verbleibendeVersuche("test@sp.ch")).isEqualTo(LoginBruteForceSchutz.MAX_VERSUCHE);
    }

    @Test
    @DisplayName("BF-04: Verschiedene E-Mails haben getrennte Zähler")
    void getrenntProEmail() {
        for (int i = 0; i < LoginBruteForceSchutz.MAX_VERSUCHE; i++) {
            schutz.fehlversuchRegistrieren("a@sp.ch");
        }
        assertThat(schutz.istGesperrt("a@sp.ch")).isGreaterThan(0);
        assertThat(schutz.istGesperrt("b@sp.ch")).isEqualTo(0);
    }

    @Test
    @DisplayName("BF-05: verbleibendeVersuche reduziert sich korrekt")
    void verbleibendeVersuche() {
        assertThat(schutz.verbleibendeVersuche("x@sp.ch")).isEqualTo(LoginBruteForceSchutz.MAX_VERSUCHE);

        schutz.fehlversuchRegistrieren("x@sp.ch");
        schutz.fehlversuchRegistrieren("x@sp.ch");

        assertThat(schutz.verbleibendeVersuche("x@sp.ch")).isEqualTo(LoginBruteForceSchutz.MAX_VERSUCHE - 2);
    }

    @Test
    @DisplayName("BF-06: Case-insensitive E-Mail-Matching")
    void caseInsensitive() {
        for (int i = 0; i < LoginBruteForceSchutz.MAX_VERSUCHE; i++) {
            schutz.fehlversuchRegistrieren("Test@SP.ch");
        }
        assertThat(schutz.istGesperrt("test@sp.ch")).isGreaterThan(0);
    }

    @Test
    @DisplayName("BF-07: bereinigen entfernt Einträge mit abgelaufener Sperre")
    void bereinigenEntferntAbgelaufeneSperre() {
        for (int i = 0; i < LoginBruteForceSchutz.MAX_VERSUCHE; i++) {
            schutz.fehlversuchRegistrieren("alt@sp.ch");
        }
        // jetzt+1h: Sperre (15min) und idle-Grenze (15min) lange überschritten
        Instant zukunft = Instant.now().plus(Duration.ofHours(1));
        assertThat(schutz.bereinigen(zukunft)).isEqualTo(1);
        assertThat(schutz.istGesperrt("alt@sp.ch")).isEqualTo(0);
        assertThat(schutz.verbleibendeVersuche("alt@sp.ch")).isEqualTo(LoginBruteForceSchutz.MAX_VERSUCHE);
    }

    @Test
    @DisplayName("BF-08: bereinigen behält aktive Sperren und entfernt idle Einträge ohne Sperre")
    void bereinigenBehaeltAktiveEntferntIdle() {
        // Account 1: gesperrt, sollte bleiben (Sperre noch aktiv in 5min)
        for (int i = 0; i < LoginBruteForceSchutz.MAX_VERSUCHE; i++) {
            schutz.fehlversuchRegistrieren("aktiv@sp.ch");
        }
        // Account 2: nur 1 Fehlversuch, idle → soll weg
        schutz.fehlversuchRegistrieren("idle@sp.ch");

        Instant in5min = Instant.now().plus(Duration.ofMinutes(5));
        // bei +5min: aktiv@ noch gesperrt (15min Sperre läuft), idle@ noch nicht idle (Grenze=15min)
        assertThat(schutz.bereinigen(in5min)).isEqualTo(0);

        Instant in30min = Instant.now().plus(Duration.ofMinutes(30));
        // bei +30min: aktiv@ Sperre abgelaufen → weg, idle@ über idle-Grenze → weg
        assertThat(schutz.bereinigen(in30min)).isEqualTo(2);
        assertThat(schutz.istGesperrt("aktiv@sp.ch")).isEqualTo(0);
    }

    @Test
    @DisplayName("BF-09: Zweitfaktor-Sperre ist vom Passwortzähler getrennt und läuft nach 15 Minuten ab")
    void zweitfaktorZaehlerIstGetrenntUndLaeuftAb() {
        Instant start = Instant.parse("2026-12-28T12:00:00Z");
        BeweglicheUhr uhr = new BeweglicheUhr(start);
        schutz = new LoginBruteForceSchutz(uhr);

        zweiterFaktorFehlversuch("test@sp.ch");
        schutz.erfolgreichenLoginRegistrieren("test@sp.ch");
        assertThat(schutz.verbleibendeZweiterFaktorVersuche("test@sp.ch")).isEqualTo(4);

        for (int i = 1; i < LoginBruteForceSchutz.MAX_VERSUCHE; i++) {
            zweiterFaktorFehlversuch("test@sp.ch");
        }
        assertThat(schutz.istZweiterFaktorGesperrt("test@sp.ch")).isGreaterThan(0);

        uhr.vorruecken(LoginBruteForceSchutz.SPERRZEIT);
        assertThat(schutz.istZweiterFaktorGesperrt("test@sp.ch")).isZero();
        assertThat(schutz.verbleibendeZweiterFaktorVersuche("test@sp.ch"))
                .isEqualTo(LoginBruteForceSchutz.MAX_VERSUCHE);
    }

    @Test
    @DisplayName("BF-10: Erfolgreicher zweiter Faktor löscht nur dessen Zähler")
    void erfolgreicherZweiterFaktorLoeschtNurSeinenZaehler() {
        schutz.fehlversuchRegistrieren("test@sp.ch");
        zweiterFaktorFehlversuch("test@sp.ch");

        schutz.erfolgreichenZweitenFaktorRegistrieren("test@sp.ch");

        assertThat(schutz.verbleibendeVersuche("test@sp.ch"))
                .isEqualTo(LoginBruteForceSchutz.MAX_VERSUCHE - 1);
        assertThat(schutz.verbleibendeZweiterFaktorVersuche("test@sp.ch"))
                .isEqualTo(LoginBruteForceSchutz.MAX_VERSUCHE);
    }

    @Test
    @DisplayName("BF-11: Gleichzeitige Fehlversuche erhalten je eine eigene Zählung")
    void gleichzeitigeZweiterFaktorFehlversucheWerdenAlleGezaehlt() throws Exception {
        int anzahl = 20;
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch pruefungenBeendet = new CountDownLatch(anzahl);
        CountDownLatch freigabe = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(anzahl)) {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < anzahl; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    var moeglicherVersuch = schutz.zweitenFaktorVersuchReservieren("test@sp.ch");
                    pruefungenBeendet.countDown();
                    if (moeglicherVersuch.isEmpty()) {
                        return 0;
                    }
                    var versuch = moeglicherVersuch.orElseThrow();
                    freigabe.await();
                    schutz.zweitenFaktorFehlversuchAbschliessen(versuch);
                    return versuch.versuchNummer();
                }));
            }
            start.countDown();
            try {
                assertThat(pruefungenBeendet.await(10, TimeUnit.SECONDS)).isTrue();
            } finally {
                freigabe.countDown();
            }
            List<Integer> versuche = new ArrayList<>();
            for (Future<Integer> future : futures) {
                Integer nummer = future.get(10, TimeUnit.SECONDS);
                if (nummer > 0) {
                    versuche.add(nummer);
                }
            }
            assertThat(versuche).containsExactlyInAnyOrderElementsOf(
                    IntStream.rangeClosed(1, LoginBruteForceSchutz.MAX_VERSUCHE).boxed().toList());
        }
        assertThat(schutz.istZweiterFaktorGesperrt("test@sp.ch")).isGreaterThan(0);
    }

    @Test
    @DisplayName("BF-12: Zweitfaktor-Sperren sind pro Konto getrennt")
    void zweitfaktorZaehlerSindProKontoGetrennt() {
        for (int i = 0; i < LoginBruteForceSchutz.MAX_VERSUCHE; i++) {
            zweiterFaktorFehlversuch("a@sp.ch");
        }

        assertThat(schutz.istZweiterFaktorGesperrt("a@sp.ch")).isGreaterThan(0);
        assertThat(schutz.istZweiterFaktorGesperrt("b@sp.ch")).isZero();
    }

    @Test
    @DisplayName("BF-13: Ablauf der Sperre neben Reservierungen lässt nie mehr als MAX_VERSUCHE Prüfungen zu")
    void ablaufNebenReservierungen() throws Exception {
        BeweglicheUhr uhr = new BeweglicheUhr(Instant.parse("2026-12-28T12:00:00Z"));
        schutz = new LoginBruteForceSchutz(uhr);
        int reservierende = 8;
        int runden = 4_000;
        // Das Zeitfenster lässt sich nicht steuern, darum viele Runden mit gemeinsamem Start
        CyclicBarrier start = new CyclicBarrier(reservierende + 1);
        try (ExecutorService pool = Executors.newFixedThreadPool(reservierende + 1)) {
            for (int runde = 0; runde < runden; runde++) {
                String email = "ablauf-" + runde + "@sp.ch";
                for (int i = 0; i < LoginBruteForceSchutz.MAX_VERSUCHE; i++) {
                    schutz.fehlversuchRegistrieren(email);
                }
                uhr.vorruecken(LoginBruteForceSchutz.SPERRZEIT);

                List<Future<Integer>> zugelassen = new ArrayList<>();
                for (int i = 0; i < reservierende; i++) {
                    zugelassen.add(pool.submit(() -> {
                        start.await(10, TimeUnit.SECONDS);
                        int anzahl = 0;
                        for (int j = 0; j < 3; j++) {
                            anzahl += schutz.passwortVersuchReservieren(email).isPresent() ? 1 : 0;
                        }
                        return anzahl;
                    }));
                }
                Future<Long> sperrpruefung = pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return schutz.istGesperrt(email);
                });

                int summe = 0;
                for (Future<Integer> anzahl : zugelassen) {
                    summe += anzahl.get(10, TimeUnit.SECONDS);
                }
                assertThat(sperrpruefung.get(10, TimeUnit.SECONDS)).isZero();
                assertThat(summe).as("Runde %d", runde).isEqualTo(LoginBruteForceSchutz.MAX_VERSUCHE);
            }
        }
    }

    @Test
    @DisplayName("BF-14: Abgebrochene und erfolgreiche Versuche hinterlassen keinen Eintrag")
    void keinEintragOhneFehlversuch() {
        for (int i = 0; i < 20; i++) {
            schutz.passwortVersuchAbbrechen(
                    schutz.passwortVersuchReservieren("abbruch-" + i + "@sp.ch").orElseThrow());
            schutz.zweitenFaktorVersuchAbbrechen(
                    schutz.zweitenFaktorVersuchReservieren("abbruch-" + i + "@sp.ch").orElseThrow());
        }
        assertThat(schutz.passwortErfolgAbschliessen(
                schutz.passwortVersuchReservieren("erfolg@sp.ch").orElseThrow())).isTrue();

        assertThat(alleEintraegeEntfernen()).isZero();
    }

    @Test
    @DisplayName("BF-15: Ein Abbruch lässt Fehlversuche und andere offene Prüfungen bestehen")
    void abbruchErhaeltBelegteEintraege() {
        var offen = schutz.passwortVersuchReservieren("offen@sp.ch").orElseThrow();
        schutz.passwortVersuchAbbrechen(schutz.passwortVersuchReservieren("offen@sp.ch").orElseThrow());
        assertThat(schutz.passwortFehlversuchAbschliessen(offen)).isEqualTo(1);

        schutz.passwortVersuchAbbrechen(schutz.passwortVersuchReservieren("offen@sp.ch").orElseThrow());
        assertThat(schutz.verbleibendeVersuche("offen@sp.ch"))
                .isEqualTo(LoginBruteForceSchutz.MAX_VERSUCHE - 1);
    }

    @Test
    @DisplayName("BF-16: Adressen über der Spaltenlänge teilen sich einen Eintrag")
    void ueberlangeAdressenTeilenSichEinenEintrag() {
        String laengsteAdresse = "a".repeat(LoginBruteForceSchutz.MAX_ADRESSLAENGE);
        for (int i = 0; i < LoginBruteForceSchutz.MAX_VERSUCHE; i++) {
            schutz.fehlversuchRegistrieren(laengsteAdresse + i);
        }

        assertThat(schutz.passwortVersuchReservieren(laengsteAdresse + "weitere")).isEmpty();
        assertThat(schutz.istGesperrt(laengsteAdresse)).isZero();
        assertThat(alleEintraegeEntfernen()).isEqualTo(1);
    }

    @Test
    @DisplayName("BF-17: Endet die Sperre während einer Prüfung, gilt deren Erfolg nicht")
    void erfolgNachEntferntemEintrag() {
        BeweglicheUhr uhr = new BeweglicheUhr(Instant.parse("2026-12-28T12:00:00Z"));
        schutz = new LoginBruteForceSchutz(uhr);
        var offen = schutz.passwortVersuchReservieren("ablauf@sp.ch").orElseThrow();
        for (int i = 0; i < LoginBruteForceSchutz.MAX_VERSUCHE; i++) {
            schutz.fehlversuchRegistrieren("ablauf@sp.ch");
        }
        uhr.vorruecken(LoginBruteForceSchutz.SPERRZEIT);
        assertThat(schutz.istGesperrt("ablauf@sp.ch")).isZero();

        assertThat(schutz.passwortErfolgAbschliessen(offen)).isFalse();
    }

    private int alleEintraegeEntfernen() {
        return schutz.bereinigen(Instant.now().plus(Duration.ofHours(1)));
    }

    private static final class BeweglicheUhr extends Clock {
        private final AtomicReference<Instant> jetzt;

        private BeweglicheUhr(Instant start) {
            jetzt = new AtomicReference<>(start);
        }

        private void vorruecken(Duration dauer) {
            jetzt.updateAndGet(zeit -> zeit.plus(dauer));
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return jetzt.get();
        }
    }

    private void zweiterFaktorFehlversuch(String email) {
        var versuch = schutz.zweitenFaktorVersuchReservieren(email).orElseThrow();
        schutz.zweitenFaktorFehlversuchAbschliessen(versuch);
    }
}

