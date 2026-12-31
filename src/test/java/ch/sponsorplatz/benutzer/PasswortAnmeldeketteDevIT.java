package ch.sponsorplatz.benutzer;

import ch.sponsorplatz.benutzer.oidc.SponsorplatzOidcUserService;
import ch.sponsorplatz.shared.config.LoginBruteForceSchutz;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:passwort-anmeldekette;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.jpa.show-sql=false"
})
class PasswortAnmeldeketteDevIT {

    private static final String PASSWORT = "Beispiel-Passwort-2026!";
    private static final String FALSCHES_PASSWORT = "nicht-das-passwort";

    @Autowired private MockMvc mockMvc;
    @Autowired private AppUserRepository benutzer;
    @Autowired private LoginBruteForceSchutz bruteForceSchutz;
    @Autowired private PasswordEncoder passwortEncoder;
    @MockitoSpyBean private PasswordEncoder ueberwachterEncoder;

    private final List<AppUser> angelegteKonten = new ArrayList<>();

    @AfterEach
    void aufraeumen() {
        for (AppUser konto : angelegteKonten) {
            bruteForceSchutz.erfolgreichenLoginRegistrieren(konto.getEmail());
            benutzer.delete(konto);
        }
        benutzer.flush();
        angelegteKonten.clear();
    }

    @Test
    @DisplayName("Die Anmeldung vergleicht Passwörter für jede Kontoart gleich")
    void anmeldungVerwendetFuerJedeKontoartEinenGueltigenPasswortvergleich() throws Exception {
        AppUser firmenkonto = neuesKonto(true, true, true);
        AppUser gesperrtesKonto = neuesKonto(false, true, false);
        gesperrtesKonto.setAktiv(false);
        benutzer.saveAndFlush(gesperrtesKonto);
        AppUser unbestaetigtesKonto = neuesKonto(false, false, false);
        AppUser normalesKonto = neuesKonto(false, true, false);
        AppUser anderesHashformat = neuesKonto(false, true, false);
        anderesHashformat.setPasswortHash("kein-bcrypt-hash");
        benutzer.saveAndFlush(anderesHashformat);
        benutzer.flush();

        List<String> adressen = List.of(
                firmenkonto.getEmail(),
                "unbekannt-" + UUID.randomUUID() + "@example.test",
                gesperrtesKonto.getEmail(),
                unbestaetigtesKonto.getEmail(),
                normalesKonto.getEmail(),
                anderesHashformat.getEmail());
        String erwarteteWeiterleitung = null;

        for (String adresse : adressen) {
            clearInvocations(ueberwachterEncoder);
            MvcResult ergebnis = mockMvc.perform(post("/login")
                            .param("username", adresse)
                            .param("password", FALSCHES_PASSWORT)
                            .with(csrf()))
                    .andReturn();

            assertThat(ergebnis.getResponse().getStatus()).isBetween(300, 399);
            if (erwarteteWeiterleitung == null) {
                erwarteteWeiterleitung = ergebnis.getResponse().getRedirectedUrl();
            } else {
                assertThat(ergebnis.getResponse().getRedirectedUrl())
                        .isEqualTo(erwarteteWeiterleitung);
            }
            assertThat(bruteForceSchutz.verbleibendeVersuche(adresse)).isEqualTo(4);

            var gespeicherterHash = org.mockito.ArgumentCaptor.forClass(String.class);
            verify(ueberwachterEncoder, times(1))
                    .matches(eq(FALSCHES_PASSWORT), gespeicherterHash.capture());
            pruefeGueltigenBcryptHash(gespeicherterHash.getValue());
            assertThat(new BCryptPasswordEncoder().matches("Pruefwert", gespeicherterHash.getValue()))
                    .isFalse();
        }
        assertThat(erwarteteWeiterleitung).isEqualTo("/login?error");
    }

    @Test
    @DisplayName("Die Anmeldung sperrt ein Firmenkonto nach fünf Fehlversuchen")
    void fehlversucheEinesFirmenkontosFuehrenZurSperre() throws Exception {
        AppUser firmenkonto = neuesKonto(true, true, true);
        clearInvocations(ueberwachterEncoder);

        for (int i = 0; i < 5; i++) {
            MvcResult ergebnis = mockMvc.perform(post("/login")
                            .param("username", firmenkonto.getEmail())
                            .param("password", FALSCHES_PASSWORT)
                            .with(csrf()))
                    .andReturn();
            assertThat(ergebnis.getResponse().getRedirectedUrl()).isEqualTo("/login?error");
        }

        assertThat(bruteForceSchutz.istGesperrt(firmenkonto.getEmail())).isPositive();

        MvcResult gesperrteAnmeldung = mockMvc.perform(post("/login")
                        .param("username", firmenkonto.getEmail())
                        .param("password", FALSCHES_PASSWORT)
                        .with(csrf()))
                .andReturn();
        assertThat(gesperrteAnmeldung.getResponse().getRedirectedUrl()).startsWith("/login?gesperrt=");

        var gepruefteHashes = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(ueberwachterEncoder, times(5))
                .matches(eq(FALSCHES_PASSWORT), gepruefteHashes.capture());
        gepruefteHashes.getAllValues().forEach(this::pruefeGueltigenBcryptHash);
    }

    private void pruefeGueltigenBcryptHash(String hash) {
        assertThat(hash).matches("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}");
    }

    private AppUser neuesKonto(boolean firmenkonto, boolean bestaetigt, boolean passwortlos) {
        AppUser konto = new AppUser();
        konto.setEmail("auth-" + UUID.randomUUID() + "@example.test");
        konto.setAnzeigename("Beispielkonto");
        konto.setEmailVerifiziert(bestaetigt);
        konto.setPasswortHash(passwortlos
                ? SponsorplatzOidcUserService.OIDC_ONLY_PASSWORT_MARKER
                : passwortEncoder.encode(PASSWORT));
        if (firmenkonto) {
            konto.setPlatformRolle(PlatformRolle.PLATFORM_ADMIN);
        }
        AppUser gespeichert = benutzer.saveAndFlush(konto);
        angelegteKonten.add(gespeichert);
        return gespeichert;
    }
}
