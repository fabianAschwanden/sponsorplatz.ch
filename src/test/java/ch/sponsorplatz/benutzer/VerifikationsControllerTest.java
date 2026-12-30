package ch.sponsorplatz.benutzer;

import ch.sponsorplatz.shared.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = VerifikationsController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("dev")
class VerifikationsControllerTest {

    private static final String MELDUNG =
            "Falls zu dieser Adresse ein unbestätigtes Konto besteht, haben wir dir einen neuen Link geschickt.";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private VerifikationsService verifikationsService;

    @MockitoBean
    private SponsorplatzUserDetailsService userDetailsService;

    @Test
    void verifizierenOhneTokenZeigtFormular() throws Exception {
        mockMvc.perform(get("/verifizieren"))
                .andExpect(status().isOk())
                .andExpect(view().name("benutzer/verifizierung"))
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .contains("name=\"email\"", "Bestätigungslink")
                        .satisfies(body -> assertThat(body.split("<h1", -1)).hasSize(2)));
    }

    @Test
    void abgelaufenerLinkZeigtFehlerUndFormular() throws Exception {
        org.mockito.Mockito.doThrow(new IllegalStateException("abgelaufen"))
                .when(verifikationsService).verifiziere("alt");

        mockMvc.perform(get("/verifizieren").param("token", "alt"))
                .andExpect(status().isOk())
                .andExpect(view().name("benutzer/verifizierung"))
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .contains("Bestätigungslink ist abgelaufen", "name=\"email\"")
                        .satisfies(body -> {
                            assertThat(body.split("<h1", -1)).hasSize(2);
                            assertThat(body.split("<h2", -1)).hasSize(2);
                        }));
    }

    @Test
    void ungueltigerLinkZeigtFehlerUndFormular() throws Exception {
        doThrow(new IllegalArgumentException("ungültig")).when(verifikationsService).verifiziere("unbekannt");

        mockMvc.perform(get("/verifizieren").param("token", "unbekannt"))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .contains("Bestätigungslink ist ungültig", "name=\"email\"")
                        .satisfies(body -> assertThat(body.split("<h1", -1)).hasSize(2)));
    }

    @Test
    void beideFehlermeldungenSindInAllenVierSprachenUebersetzt() throws Exception {
        doThrow(new IllegalArgumentException("ungültig")).when(verifikationsService).verifiziere("ungueltig");
        doThrow(new IllegalStateException("abgelaufen")).when(verifikationsService).verifiziere("abgelaufen");

        for (String[] spracheUndFehler : new String[][]{
                {"de", "Dieser Bestätigungslink ist ungültig", "Dieser Bestätigungslink ist abgelaufen"},
                {"en", "This confirmation link is invalid", "This confirmation link has expired"},
                {"fr", "Demande-en un nouveau", "Ce lien de confirmation a expiré"},
                {"it", "Questo link di conferma non è valido", "Questo link di conferma è scaduto"}}) {
            for (int fehlerIndex = 1; fehlerIndex <= 2; fehlerIndex++) {
                String token = fehlerIndex == 1 ? "ungueltig" : "abgelaufen";
                String erwarteteMeldung = spracheUndFehler[fehlerIndex];
                mockMvc.perform(get("/verifizieren")
                                .param("lang", spracheUndFehler[0])
                                .param("token", token))
                        .andExpect(status().isOk())
                        .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                                .contains(erwarteteMeldung));
            }
        }
    }

    @Test
    void postIstPublicUndZeigtImmerDieselbeBestaetigung() throws Exception {
        String inhalt = mockMvc.perform(post("/verifizieren")
                        .param("email", "kontakt@example.test")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("benutzer/verifizierung"))
                .andExpect(model().attribute("anfrageGesendet", true))
                .andReturn().getResponse().getContentAsString();

        assertThat(inhalt).contains(MELDUNG);
        assertThat(inhalt).contains("href=\"/login\"");
        assertThat(inhalt).doesNotContain("kontakt@example.test");
        assertThat(inhalt.split("<h1", -1)).hasSize(2);
        verify(verifikationsService).fordereVerifikationslinkErneutAn("kontakt@example.test");
    }

    @Test
    void postOhneCsrfWirdAbgelehnt() throws Exception {
        mockMvc.perform(post("/verifizieren").param("email", "kontakt@example.test"))
                .andExpect(status().isForbidden());
    }

    @Test
    void gueltigerTokenBleibtUnveraendert() throws Exception {
        mockMvc.perform(get("/verifizieren").param("token", "gueltig"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("erfolg", true))
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .contains("Du kannst dich jetzt anmelden.")
                        .satisfies(body -> assertThat(body.split("<h1", -1)).hasSize(2)));

        verify(verifikationsService).verifiziere("gueltig");
    }
}
