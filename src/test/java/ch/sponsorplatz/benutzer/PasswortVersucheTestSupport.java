package ch.sponsorplatz.benutzer;

import ch.sponsorplatz.shared.config.LoginBruteForceSchutz;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
abstract class PasswortVersucheTestSupport {

    private static final String PASSWORT = "Beispiel-Passwort-2026!";
    private static final String FALSCHES_PASSWORT = "nicht-das-passwort";

    @Autowired private MockMvc mockMvc;
    @Autowired private AppUserRepository benutzer;
    @Autowired private LoginBruteForceSchutz bruteForceSchutz;
    @Autowired private PasswordEncoder passwortEncoder;
    @MockitoSpyBean private PasswordEncoder ueberwachterEncoder;

    private final AtomicInteger gepruefteFalschePasswoerter = new AtomicInteger();
    private final AtomicBoolean halteRichtigenVersuch = new AtomicBoolean();
    private final CountDownLatch richtigerVersuchErreicht = new CountDownLatch(1);
    private final CountDownLatch richtigerVersuchFortsetzen = new CountDownLatch(1);
    private AppUser konto;

    @AfterEach
    void aufraeumen() {
        richtigerVersuchFortsetzen.countDown();
        if (konto != null) {
            bruteForceSchutz.erfolgreichenLoginRegistrieren(konto.getEmail());
            benutzer.delete(konto);
            benutzer.flush();
        }
    }

    @Test
    @DisplayName("AUTH-2FA-S-25: Passwort-Versuche werden reserviert wie Codes")
    void passwortVersucheMitMehrerenAnfragen() throws Exception {
        richteEncoderUeberwachungEin();
        konto = erstelleKonto();
        int anzahl = 30;
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(anzahl)) {
            List<Future<MvcResult>> antworten = new ArrayList<>();
            for (int i = 0; i < anzahl; i++) {
                antworten.add(pool.submit(() -> {
                    start.await();
                    return mockMvc.perform(post("/login")
                                    .param("username", konto.getEmail())
                                    .param("password", FALSCHES_PASSWORT)
                                    .with(csrf()))
                            .andReturn();
                }));
            }
            start.countDown();
            for (Future<MvcResult> antwort : antworten) {
                assertThat(antwort.get().getResponse().getStatus()).isBetween(300, 399);
            }
        }

        assertThat(gepruefteFalschePasswoerter.get()).isEqualTo(5);
        assertThat(bruteForceSchutz.istGesperrt(konto.getEmail())).isPositive();
    }

    @Test
    @DisplayName("AUTH-2FA-S-25: Passwort-Versuche werden reserviert wie Codes")
    void passwortVersucheMitGesteuertemAblauf() throws Exception {
        richteEncoderUeberwachungEin();
        konto = erstelleKonto();
        halteRichtigenVersuch.set(true);

        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            Future<MvcResult> antwort = pool.submit(() -> mockMvc.perform(post("/login")
                            .param("username", konto.getEmail())
                            .param("password", PASSWORT)
                            .with(csrf()))
                    .andReturn());
            assertThat(richtigerVersuchErreicht.await(10, TimeUnit.SECONDS)).isTrue();
            for (int i = 0; i < 5; i++) {
                bruteForceSchutz.fehlversuchRegistrieren(konto.getEmail());
            }
            richtigerVersuchFortsetzen.countDown();

            MvcResult ergebnis = antwort.get();
            assertThat(ergebnis.getResponse().getRedirectedUrl()).startsWith("/login?gesperrt=");
            assertThat(ergebnis.getRequest().getSession(false)).isNull();
        }
        assertThat(bruteForceSchutz.istGesperrt(konto.getEmail())).isPositive();
    }

    private void richteEncoderUeberwachungEin() throws Exception {
        doAnswer(aufruf -> {
            String klartext = aufruf.getArgument(0);
            boolean gueltig = (boolean) aufruf.callRealMethod();
            if (FALSCHES_PASSWORT.equals(klartext)) {
                gepruefteFalschePasswoerter.incrementAndGet();
            }
            if (PASSWORT.equals(klartext) && halteRichtigenVersuch.get()) {
                richtigerVersuchErreicht.countDown();
                if (!richtigerVersuchFortsetzen.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Der Test konnte den Anmeldeversuch nicht fortsetzen.");
                }
            }
            return gueltig;
        }).when(ueberwachterEncoder).matches(anyString(), anyString());
    }

    private AppUser erstelleKonto() {
        AppUser neu = new AppUser();
        neu.setEmail("auth-" + UUID.randomUUID() + "@example.test");
        neu.setAnzeigename("Beispielkonto");
        neu.setEmailVerifiziert(true);
        neu.setPasswortHash(ueberwachterEncoder.encode(PASSWORT));
        return benutzer.saveAndFlush(neu);
    }
}
