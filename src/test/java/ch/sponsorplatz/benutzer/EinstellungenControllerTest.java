package ch.sponsorplatz.benutzer;

import ch.sponsorplatz.benutzer.application.KontoLoeschungLetzteEigentuemerschaftException;
import ch.sponsorplatz.benutzer.application.KontoLoeschungBestaetigungException;
import ch.sponsorplatz.shared.exception.GlobalExceptionHandler;

import ch.sponsorplatz.shared.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.List;
import java.util.UUID;
import java.time.Instant;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = EinstellungenController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("dev")
class EinstellungenControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BenutzerDatenExport datenExport;

    @MockitoBean
    private AppUserService appUserService;

    @MockitoBean
    private ProfilbildSpeicherung profilbildSpeicherung;

    @MockitoBean
    private KontoLoeschungService kontoLoeschungService;

    @MockitoBean
    private SponsorplatzUserDetailsService userDetailsService;

    /** EINST-01: Datenexport liefert JSON mit Content-Disposition. */
    @Test
    @WithMockUser(username = "max@example.com")
    void datenExportLiefertJson() throws Exception {
        AppUser user = new AppUser();
        user.setId(UUID.randomUUID());
        user.setEmail("max@example.com");

        when(appUserService.findeIdNachEmail("max@example.com")).thenReturn(user.getId());
        when(datenExport.exportiere(user.getId()))
                .thenReturn(Map.of("benutzer", Map.of("email", "max@example.com")));

        mockMvc.perform(get("/einstellungen/datenexport"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/json"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"sponsorplatz-export.json\""))
                .andExpect(jsonPath("$.benutzer.email").value("max@example.com"));
    }

    /** EINST-02: Datenexport ohne Login → Redirect. */
    @Test
    void datenExportOhneLoginRedirected() throws Exception {
        mockMvc.perform(get("/einstellungen/datenexport"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(username = "max@example.com")
    void oidcKontoSiehtEmailStattPasswortAlsLoeschbestaetigung() throws Exception {
        UUID userId = UUID.randomUUID();
        stubEinstellungen(userId, true);

        mockMvc.perform(get("/einstellungen"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"emailBestaetigung\"")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("name=\"passwort\""))));
    }

    @Test
    @WithMockUser(username = "max@example.com")
    void passwortkontoSiehtPasswortStattEmailAlsLoeschbestaetigung() throws Exception {
        UUID userId = UUID.randomUUID();
        stubEinstellungen(userId, false);

        mockMvc.perform(get("/einstellungen"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"passwort\"")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("name=\"emailBestaetigung\""))));
    }

    @Test
    @WithMockUser(username = "max@example.com")
    void zeigtHinweisLetzteEigentuemerschaftMitOrganisationUndLoeschlink() throws Exception {
        UUID userId = UUID.randomUUID();
        stubEinstellungen(userId, false);
        var organisation = new KontoLoeschungLetzteEigentuemerschaftException.OrganisationHinweis(
                "Beispielverein", "beispielverein");

        mockMvc.perform(get("/einstellungen")
                        .flashAttr("fehlermeldungKey", "einstellungen.loeschung.letzteEigentuemerschaft")
                        .flashAttr("betroffeneOrganisationen", List.of(organisation)))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Beispielverein")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "/organisationen/beispielverein/loeschauftrag")));
    }

    @Test
    @WithMockUser(username = "max@example.com")
    void kontoLoeschenOhneBestaetigungWirdAbgelehnt() throws Exception {
        mockMvc.perform(post("/einstellungen/konto-loeschen")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/einstellungen"))
                .andExpect(flash().attribute(
                        "fehlermeldungKey", "einstellungen.loeschung.bestaetigungErforderlich"));
    }

    @Test
    @WithMockUser(username = "max@example.com")
    void falschesPasswortLeitetMitHinweisZurEinstellungZurueck() throws Exception {
        UUID userId = UUID.randomUUID();
        when(appUserService.findeIdNachEmail("max@example.com")).thenReturn(userId);
        doThrow(new KontoLoeschungBestaetigungException())
                .when(kontoLoeschungService).loescheKonto(userId, "falsch", null);

        mockMvc.perform(post("/einstellungen/konto-loeschen")
                        .param("passwort", "falsch")
                        .param("bestaetigung", "true")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/einstellungen"))
                .andExpect(flash().attribute(
                        "fehlermeldungKey", "einstellungen.loeschung.bestaetigungFehlgeschlagen"));
    }

    @Test
    @WithMockUser(username = "max@example.com")
    void passwortkontoKannKontoloeschungBestaetigen() throws Exception {
        UUID userId = UUID.randomUUID();
        when(appUserService.findeIdNachEmail("max@example.com")).thenReturn(userId);

        mockMvc.perform(post("/einstellungen/konto-loeschen")
                        .param("passwort", "richtig")
                        .param("bestaetigung", "true")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));

        verify(kontoLoeschungService).loescheKonto(userId, "richtig", null);
    }

    @Test
    @WithMockUser(username = "max@example.com")
    void oidcEmailBestaetigungLeitetBeiFehlerZurEinstellungZurueck() throws Exception {
        UUID userId = UUID.randomUUID();
        when(appUserService.findeIdNachEmail("max@example.com")).thenReturn(userId);
        doThrow(new KontoLoeschungBestaetigungException())
                .when(kontoLoeschungService).loescheKonto(userId, null, "falsch@example.com");

        mockMvc.perform(post("/einstellungen/konto-loeschen")
                        .param("emailBestaetigung", "falsch@example.com")
                        .param("bestaetigung", "true")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/einstellungen"))
                .andExpect(flash().attribute(
                        "fehlermeldungKey", "einstellungen.loeschung.bestaetigungFehlgeschlagen"));
    }

    @Test
    @WithMockUser(username = "max@example.com")
    void oidcKontoKannKontoloeschungMitEmailBestaetigen() throws Exception {
        UUID userId = UUID.randomUUID();
        when(appUserService.findeIdNachEmail("max@example.com")).thenReturn(userId);

        mockMvc.perform(post("/einstellungen/konto-loeschen")
                        .param("emailBestaetigung", "max@example.com")
                        .param("bestaetigung", "true")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));

        verify(kontoLoeschungService).loescheKonto(userId, null, "max@example.com");
    }

    @Test
    @WithMockUser(username = "max@example.com")
    void letzteEigentuemerschaftLeitetMitBetroffenenOrganisationenZurueck() throws Exception {
        UUID userId = UUID.randomUUID();
        when(appUserService.findeIdNachEmail("max@example.com")).thenReturn(userId);
        var exception = new KontoLoeschungLetzteEigentuemerschaftException(
                List.of(new KontoLoeschungLetzteEigentuemerschaftException.OrganisationHinweis(
                        "Beispielverein", "beispielverein")));
        doThrow(exception).when(kontoLoeschungService).loescheKonto(userId, "passwort", null);

        mockMvc.perform(post("/einstellungen/konto-loeschen")
                        .param("passwort", "passwort")
                        .param("bestaetigung", "true")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/einstellungen"))
                .andExpect(flash().attribute(
                        "fehlermeldungKey", "einstellungen.loeschung.letzteEigentuemerschaft"))
                .andExpect(flash().attributeExists("betroffeneOrganisationen"));
    }

    /** EINST-03: POST /einstellungen/passwort → Redirect mit Erfolgsmeldung. */
    @Test
    @WithMockUser(username = "max@example.com")
    void passwortAendernErfolgreich() throws Exception {
        AppUser user = new AppUser();
        user.setId(UUID.randomUUID());
        user.setEmail("max@example.com");
        when(appUserService.findeIdNachEmail("max@example.com")).thenReturn(user.getId());

        mockMvc.perform(post("/einstellungen/passwort")
                        .param("altesPasswort", "alt123456")
                        .param("neuesPasswort", "neu123456")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/einstellungen"))
                .andExpect(flash().attributeExists("erfolgsMeldung"));

        verify(appUserService).aenderePasswort(user.getId(), "alt123456", "neu123456");
    }

    private void stubEinstellungen(UUID userId, boolean oidcKonto) {
        when(appUserService.findeIdNachEmail("max@example.com")).thenReturn(userId);
        when(appUserService.findeProfilViewNachEmail("max@example.com")).thenReturn(
                new ProfilView(userId, "max@example.com", "Max Muster", "de_CH", null, null,
                        null, null, null, null, null, Instant.now()));
        when(appUserService.findeProfilFormularNachEmail("max@example.com")).thenReturn(new ProfilFormDto());
        when(kontoLoeschungService.istOidcKonto(userId)).thenReturn(oidcKonto);
    }
}

