package ch.sponsorplatz.pilotanfrage.adapter.in.web;

import ch.sponsorplatz.benutzer.AppUserService;
import ch.sponsorplatz.benutzer.SponsorplatzUserDetailsService;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageVerwaltungService;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageVerwaltungView;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageZusageErgebnis;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageBereich;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageStatus;
import ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt;
import ch.sponsorplatz.shared.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(controllers = AdminPilotAnfrageController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("dev")
class AdminPilotAnfrageControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private SponsorplatzUserDetailsService userDetailsService;
    @MockitoBean private AppUserService appUserService;
    @MockitoBean private PilotAnfrageVerwaltungService verwaltung;

    @Test
    @WithMockUser(username = "user@example.test")
    void listeIstFuerNichtAdminsGesperrt() throws Exception {
        mockMvc.perform(get("/admin/pilot-anfragen"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "moderator@example.test", roles = "PLATFORM_MODERATOR")
    void nichtAdminKannKeineMarkenzuordnungBestaetigen() throws Exception {
        mockMvc.perform(post("/admin/pilot-anfragen/{id}/zusage", UUID.randomUUID())
                        .param("bestehendeMarkeBestaetigen", "true"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin@example.test", roles = "PLATFORM_ADMIN")
    void listeIstFuerPlattformAdminsErreichbar() throws Exception {
        UUID adminId = UUID.randomUUID();
        when(appUserService.findeOptionalIdNachEmail("admin@example.test")).thenReturn(Optional.of(adminId));
        when(verwaltung.findeAlle(adminId, null)).thenReturn(List.of(
                markenAnfrage("Beispielmarke", false),
                markenAnfrage("Weitere Beispielmarke", true),
                markenAnfrage("Marke mit offener Einladung", false, true),
                importierteAnfrageOhnePlz()));

        mockMvc.perform(get("/admin/pilot-anfragen"))
                .andExpect(status().isOk())
                .andExpect(view().name("pilotanfrage/admin-liste"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Der bestehenden Marke «Beispielmarke» zuordnen")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Die bestehende Marke hat noch keine Mitglieder.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Die bestehende Marke hat bereits mindestens ein Mitglied.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Eine Zusage an diese Marke ist nicht möglich.")))
                .andExpect(content().string(containsString(
                        "Für die bestehende Marke besteht bereits eine offene Einladung.")))
                .andExpect(content().string(containsString("PLZ fehlt")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "bestehendeMarkeBestaetigen")));
    }

    @Test
    @WithMockUser(username = "admin@example.test", roles = "PLATFORM_ADMIN")
    void zusageBeiOffenerEinladungZeigtVerstaendlichenHinweis() throws Exception {
        UUID anfrageId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        when(appUserService.findeOptionalIdNachEmail("admin@example.test")).thenReturn(Optional.of(adminId));
        when(verwaltung.sageZu(anfrageId, adminId, true))
                .thenReturn(PilotAnfrageZusageErgebnis.MARKE_HAT_OFFENE_EINLADUNGEN);

        mockMvc.perform(post("/admin/pilot-anfragen/{id}/zusage", anfrageId)
                        .with(csrf())
                        .param("bestehendeMarkeBestaetigen", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("fehlermeldung",
                        containsString("offene Einladung")));
    }

    private PilotAnfrageVerwaltungView markenAnfrage(String name, boolean hatMitglieder) {
        return markenAnfrage(name, hatMitglieder, false);
    }

    private PilotAnfrageVerwaltungView markenAnfrage(
            String name, boolean hatMitglieder, boolean hatOffeneEinladungen) {
        java.time.Instant zeitpunkt = java.time.Instant.parse("2026-12-01T10:00:00Z");
        PilotAnfrage anfrage = new PilotAnfrage(
                PilotAnfrageRolle.SPONSOR, name, null, PilotSponsorArt.MARKE,
                "8000", "Beispielort", "Beispiel", "Kontakt", "kontakt@example.test",
                "", "", "", "", "", "", "", "", "", "", "", false, zeitpunkt, zeitpunkt);
        return new PilotAnfrageVerwaltungView(
                UUID.randomUUID(), anfrage, PilotAnfrageStatus.NEU, null, null,
                name, hatMitglieder, hatOffeneEinladungen);
    }

    private PilotAnfrageVerwaltungView importierteAnfrageOhnePlz() {
        java.time.Instant zeitpunkt = java.time.Instant.parse("2026-12-01T10:00:00Z");
        PilotAnfrage anfrage = new PilotAnfrage(
                PilotAnfrageRolle.VEREIN, "Beispielverein ohne PLZ", PilotAnfrageBereich.BALLSPORT, null,
                "", "Beispielort", "Beispiel", "Kontakt", "verein@example.org",
                "", "", "", "", "", "", "", "", "", "", "", false, zeitpunkt, zeitpunkt);
        return new PilotAnfrageVerwaltungView(
                UUID.randomUUID(), anfrage, PilotAnfrageStatus.NEU, null, null,
                null, null, null, null, null, "HOSTPOINT");
    }
}
