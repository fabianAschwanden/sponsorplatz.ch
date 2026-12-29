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
import java.util.concurrent.Future;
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
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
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
            pruefungenBeendet.await();
            freigabe.countDown();
            List<Integer> versuche = new ArrayList<>();
            for (Future<Integer> future : futures) {
                Integer nummer = future.get();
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
    @DisplayName("BF-13: Passwort-Versuche werden reserviert wie Codes")
    void ablaufNebenReservierungen() throws Exception {
        Instant startZeit = Instant.parse("2026-12-28T12:00:00Z");
        BeweglicheUhr uhr = new BeweglicheUhr(startZeit);
        schutz = new LoginBruteForceSchutz(uhr);
        for (int i = 0; i < LoginBruteForceSchutz.MAX_VERSUCHE; i++) {
            schutz.fehlversuchRegistrieren("ablauf@sp.ch");
        }
        uhr.vorruecken(LoginBruteForceSchutz.SPERRZEIT);

        int anzahl = 30;
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(anzahl)) {
            List<Future<LoginBruteForceSchutz.PasswortVersuch>> reservierungen = new ArrayList<>();
            for (int i = 0; i < anzahl; i++) {
                reservierungen.add(pool.submit(() -> {
                    start.await();
                    return schutz.passwortVersuchReservieren("ablauf@sp.ch").orElse(null);
                }));
            }
            Future<Boolean> sperrpruefung = pool.submit(() -> {
                start.await();
                return schutz.istGesperrt("ablauf@sp.ch") == 0;
            });
            start.countDown();
            List<LoginBruteForceSchutz.PasswortVersuch> zugelasseneVersuche = new ArrayList<>();
            for (Future<LoginBruteForceSchutz.PasswortVersuch> reservierung : reservierungen) {
                var versuch = reservierung.get();
                if (versuch != null) {
                    zugelasseneVersuche.add(versuch);
                }
            }
            assertThat(sperrpruefung.get()).isTrue();
            assertThat(zugelasseneVersuche).hasSizeLessThanOrEqualTo(LoginBruteForceSchutz.MAX_VERSUCHE);
            zugelasseneVersuche.forEach(schutz::passwortVersuchAbbrechen);
        }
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

