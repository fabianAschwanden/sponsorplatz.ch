package ch.sponsorplatz.benutzer;

import ch.sponsorplatz.shared.mail.MailVersand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Testcontainers
@Import(VerifikationsPostgresIT.TestClockConfig.class)
class VerifikationsPostgresIT {

    private static final Instant JETZT = Instant.parse("2026-12-30T12:00:00Z");
    private static final String PASSWORT = "Verifikations-Passwort-2026!";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(
            DockerImageName.parse("postgres:17-alpine"))
            .withDatabaseName("sponsorplatz_verifizierung")
            .withUsername("test")
            .withPassword("test");

    @Autowired private MockMvc mockMvc;
    @Autowired private AppUserRepository benutzer;
    @Autowired private PasswordEncoder passwortEncoder;
    @Autowired private TestClock clock;

    @MockitoBean
    private MailVersand mailVersand;

    @BeforeEach
    void setzeZeit() {
        clock.set(JETZT);
    }

    @Test
    void alleKontozustaendeLiefernDieselbeAntwortUndNurEinAktivesUnbestaetigtesKontoErhaeltMail()
            throws Exception {
        AppUser unbestaetigt = konto("unbestaetigt@example.test", false, true, "abgelaufen");
        konto("bestaetigt@example.test", true, true, null);
        konto("deaktiviert@example.test", false, false, null);
        AppUser geloeschtesKonto = konto("geloescht@example.test", false, true, null);
        benutzer.delete(geloeschtesKonto);
        benutzer.flush();

        MvcResult unbekannt = anfordern("unbekannt@example.test");
        MvcResult aktiv = anfordern(" UNBESTAETIGT@example.test ");
        MvcResult bestaetigt = anfordern("bestaetigt@example.test");
        MvcResult deaktiviert = anfordern("deaktiviert@example.test");
        MvcResult geloescht = anfordern("geloescht@example.test");

        String antwort = unbekannt.getResponse().getContentAsString();
        assertThat(unbekannt.getResponse().getStatus()).isEqualTo(200);
        for (MvcResult result : new MvcResult[]{aktiv, bestaetigt, deaktiviert, geloescht}) {
            assertThat(result.getResponse().getStatus()).isEqualTo(unbekannt.getResponse().getStatus());
            assertThat(result.getResponse().getContentAsString()).isEqualTo(antwort);
        }
        assertThat(antwort).contains(
                "Falls zu dieser Adresse ein unbestätigtes Konto besteht, haben wir dir einen neuen Link geschickt.")
                .doesNotContain("unbestaetigt@example.test");
        assertThat(benutzer.findById(unbestaetigt.getId()).orElseThrow().getVerifikationsToken())
                .isNotEqualTo("abgelaufen");

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                verify(mailVersand).sendeHtml(eq("unbestaetigt@example.test"), any(), any()));
        verify(mailVersand, times(1)).sendeHtml(eq("unbestaetigt@example.test"), any(), any());
        verify(mailVersand, times(1)).sendeHtml(any(), any(), any());
    }

    @Test
    void zweiterLinkWirdErstNachFuenfMinutenAusgestellt() throws Exception {
        AppUser user = konto("limit@example.test", false, true, null);

        anfordern(user.getEmail());
        String ersterToken = benutzer.findById(user.getId()).orElseThrow().getVerifikationsToken();
        clock.advance(Duration.ofMinutes(4));
        anfordern(user.getEmail());
        assertThat(benutzer.findById(user.getId()).orElseThrow().getVerifikationsToken()).isEqualTo(ersterToken);

        clock.advance(Duration.ofMinutes(1));
        anfordern(user.getEmail());
        String zweiterToken = benutzer.findById(user.getId()).orElseThrow().getVerifikationsToken();
        assertThat(zweiterToken).isNotEqualTo(ersterToken);
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                verify(mailVersand, times(2)).sendeHtml(eq(user.getEmail()), any(), any()));
    }

    @Test
    void gleichzeitigeAnfragenErzeugenJeRundeGenauEinenTokenUndEineMail() throws Exception {
        for (int runde = 0; runde < 60; runde++) {
            int aktuelleRunde = runde;
            String email = "parallel-" + aktuelleRunde + "@example.test";
            AppUser user = konto(email, false, true, null);
            CyclicBarrier start = new CyclicBarrier(3);
            try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
                Future<MvcResult> erste = executor.submit(() -> {
                    start.await(5, TimeUnit.SECONDS);
                    return anfordern(user.getEmail(), "192.0.2." + (aktuelleRunde + 1));
                });
                Future<MvcResult> zweite = executor.submit(() -> {
                    start.await(5, TimeUnit.SECONDS);
                    return anfordern(user.getEmail(), "198.51.100." + (aktuelleRunde + 1));
                });
                start.await(5, TimeUnit.SECONDS);
                MvcResult ersteAntwort = erste.get(5, TimeUnit.SECONDS);
                MvcResult zweiteAntwort = zweite.get(5, TimeUnit.SECONDS);
                assertThat(ersteAntwort.getResponse().getStatus()).isEqualTo(200);
                assertThat(zweiteAntwort.getResponse().getStatus()).isEqualTo(200);
                assertThat(ersteAntwort.getResponse().getContentAsString())
                        .isEqualTo(zweiteAntwort.getResponse().getContentAsString());
            }

            assertThat(benutzer.findById(user.getId()).orElseThrow().getVerifikationsToken()).isNotBlank();
            await().during(Duration.ofMillis(150)).atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                    verify(mailVersand, times(aktuelleRunde + 1)).sendeHtml(any(), any(), any()));
            verify(mailVersand).sendeHtml(eq(email), any(), any());
        }
    }

    @Test
    void alterLinkWirdUngueltigNeuerLinkBestaetigtUndLoginIstDanachMoeglich() throws Exception {
        AppUser user = konto("link@example.test", false, true, "alter-token");

        anfordern(user.getEmail());
        String neuerToken = benutzer.findById(user.getId()).orElseThrow().getVerifikationsToken();
        assertThat(neuerToken).isNotEqualTo("alter-token");

        mockMvc.perform(get("/verifizieren").param("token", "alter-token"))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .contains("Bestätigungslink ist ungültig", "name=\"email\""));
        mockMvc.perform(get("/verifizieren").param("token", neuerToken))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .contains("Du kannst dich jetzt anmelden."));

        assertThat(benutzer.findById(user.getId()).orElseThrow().isEmailVerifiziert()).isTrue();
        mockMvc.perform(post("/login")
                        .param("username", user.getEmail())
                        .param("password", PASSWORT)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(result -> assertThat(result.getResponse().getRedirectedUrl())
                        .doesNotContain("/login?error"));
    }

    @Test
    void fehlenderCsrfTokenLehntAnforderungAb() throws Exception {
        mockMvc.perform(post("/verifizieren").param("email", "kontakt@example.test"))
                .andExpect(status().isForbidden());
    }

    @Test
    void mailfehlerAendertDieAntwortNicht() throws Exception {
        AppUser user = konto("mailfehler@example.test", false, true, null);
        doThrow(new IllegalStateException("Versand fehlgeschlagen"))
                .when(mailVersand).sendeHtml(any(), any(), any());

        MvcResult result = anfordern(user.getEmail());

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(result.getResponse().getContentAsString())
                .contains("Falls zu dieser Adresse ein unbestätigtes Konto besteht");
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                verify(mailVersand).sendeHtml(eq(user.getEmail()), any(), any()));
    }

    @Test
    void langsamerMailversandBlockiertDieAntwortNicht() throws Exception {
        AppUser user = konto("langsam@example.test", false, true, null);
        CountDownLatch mailGestartet = new CountDownLatch(1);
        CountDownLatch mailFreigeben = new CountDownLatch(1);
        org.mockito.Mockito.doAnswer(invocation -> {
            mailGestartet.countDown();
            mailFreigeben.await();
            return null;
        }).when(mailVersand).sendeHtml(any(), any(), any());

        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            try {
                Future<MvcResult> antwort = executor.submit(() -> anfordern(user.getEmail()));
                assertThat(mailGestartet.await(5, TimeUnit.SECONDS)).isTrue();
                MvcResult result = antwort.get(1, TimeUnit.SECONDS);
                assertThat(result.getResponse().getStatus()).isEqualTo(200);
            } finally {
                mailFreigeben.countDown();
            }
        }
    }

    @Test
    void nulzeichenInEmailUndTokenZeigenDieUeblicheSeite() throws Exception {
        String emailMitNul = "kontakt" + (char) 0 + "@example.test";
        mockMvc.perform(post("/verifizieren")
                        .param("email", emailMitNul)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .contains("Falls zu dieser Adresse ein unbestätigtes Konto besteht"));

        String tokenMitNul = "ungueltig" + (char) 0;
        mockMvc.perform(get("/verifizieren").param("token", tokenMitNul))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .contains("Bestätigungslink ist ungültig", "name=\"email\""));
    }

    private MvcResult anfordern(String email) throws Exception {
        return anfordern(email, null);
    }

    private MvcResult anfordern(String email, String ip) throws Exception {
        var anfrage = post("/verifizieren")
                .param("email", email)
                .with(csrf());
        if (ip != null) {
            anfrage.header("X-Forwarded-For", ip);
        }
        return mockMvc.perform(anfrage)
                .andExpect(status().isOk())
                .andReturn();
    }

    private AppUser konto(String email, boolean bestaetigt, boolean aktiv, String token) {
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setAnzeigename("Beispiel <&>");
        user.setPasswortHash(passwortEncoder.encode(PASSWORT));
        user.setEmailVerifiziert(bestaetigt);
        user.setAktiv(aktiv);
        user.setVerifikationsToken(token);
        user.setTokenGueltigBis(token == null ? null : clock.instant().minus(Duration.ofMinutes(1)));
        return benutzer.saveAndFlush(user);
    }

    @TestConfiguration
    static class TestClockConfig {

        @Bean
        @Primary
        TestClock verifikationsTestClock() {
            return new TestClock();
        }
    }

    static class TestClock extends Clock {

        private final AtomicReference<Instant> instant = new AtomicReference<>(JETZT);

        void set(Instant neueZeit) {
            instant.set(neueZeit);
        }

        void advance(Duration dauer) {
            instant.updateAndGet(aktuell -> aktuell.plus(dauer));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant.get();
        }
    }
}
