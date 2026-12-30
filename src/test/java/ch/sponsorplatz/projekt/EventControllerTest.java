package ch.sponsorplatz.projekt;

import ch.sponsorplatz.organisation.AccessControl;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationService;
import ch.sponsorplatz.shared.config.SecurityConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = EventController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("dev")
class EventControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private EventService eventService;
    @MockitoBean private OrganisationService organisationService;
    @MockitoBean private AccessControl accessControl;
    @MockitoBean private MedienAssetService medienAssetService;

    @Test
    @DisplayName("EVT-02: POST .../events/speichern ohne Edit-Recht -> 403")
    @WithMockUser(username = "user@test.ch")
    void speichernOhneRechtVerboten() throws Exception {
        Organisation org = new Organisation();
        org.setId(UUID.randomUUID());
        org.setSlug("fc-test");
        when(organisationService.findeNachSlug("fc-test")).thenReturn(Optional.of(org));
        when(accessControl.kannOrgEditieren(any(), any())).thenReturn(false);

        mockMvc.perform(post("/organisationen/fc-test/events/speichern")
                        .param("name", "Sommerfest")
                        .param("datum", "2026-07-15")
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("EVT-02b: POST .../events/speichern mit Edit-Recht -> 302 Redirect")
    @WithMockUser(username = "user@test.ch")
    void speichernMitRechtErlaubt() throws Exception {
        UUID orgId = UUID.randomUUID();
        when(organisationService.findeIdNachSlug("fc-test")).thenReturn(orgId);
        when(accessControl.kannOrgEditieren(eq(orgId), any())).thenReturn(true);

        mockMvc.perform(post("/organisationen/fc-test/events/speichern")
                        .param("name", "Sommerfest")
                        .param("datum", "2026-07-15")
                        .param("ort", "Beispielort")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("POST Anlass ändern ohne Bearbeitungsrecht -> 403")
    @WithMockUser(username = "user@test.ch")
    void aendernOhneRechtVerboten() throws Exception {
        UUID orgId = UUID.randomUUID();
        when(organisationService.findeIdNachSlug("fc-test")).thenReturn(orgId);
        when(accessControl.kannOrgEditieren(eq(orgId), any())).thenReturn(false);

        mockMvc.perform(post("/organisationen/fc-test/events/{eventId}/speichern", UUID.randomUUID())
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST Anlass löschen ohne Bearbeitungsrecht -> 403")
    @WithMockUser(username = "user@test.ch")
    void loeschenOhneRechtVerboten() throws Exception {
        UUID orgId = UUID.randomUUID();
        when(organisationService.findeIdNachSlug("fc-test")).thenReturn(orgId);
        when(accessControl.kannOrgEditieren(eq(orgId), any())).thenReturn(false);

        mockMvc.perform(post("/organisationen/fc-test/events/{eventId}/loeschen", UUID.randomUUID())
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Anlassbild hochladen verlangt Bearbeitungsrecht und leitet zur Bearbeiten-Seite")
    @WithMockUser(username = "user@test.ch")
    void bildHochladenMitRechtLeitetZurBearbeitenSeite() throws Exception {
        UUID orgId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        when(organisationService.findeIdNachSlug("fc-test")).thenReturn(orgId);
        when(accessControl.kannOrgEditieren(eq(orgId), any())).thenReturn(true);
        when(eventService.findeViewNachOrgUndId(orgId, eventId)).thenReturn(
                        new EventView(eventId, "Turnier", "turnier", null, "Bern",
                                java.time.LocalDate.now().plusDays(2), null, null, "Verein", "fc-test"));

        mockMvc.perform(multipart("/organisationen/fc-test/events/{eventId}/bild", eventId)
                                .file(new MockMultipartFile("datei", "bild.jpg", "image/jpeg", new byte[] {1, 2, 3}))
                                .with(csrf()))
                        .andExpect(status().is3xxRedirection())
                        .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                                .redirectedUrl("/organisationen/fc-test/events/" + eventId + "/bearbeiten"));
    }

    @Test
    @DisplayName("Anlassbild ohne CSRF-Token wird abgelehnt")
    @WithMockUser(username = "user@test.ch")
    void bildHochladenOhneCsrfWirdAbgelehnt() throws Exception {
        mockMvc.perform(multipart("/organisationen/fc-test/events/{eventId}/bild", UUID.randomUUID())
                                .file(new MockMultipartFile("datei", "bild.jpg", "image/jpeg", new byte[] {1, 2, 3})))
                        .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Anlassbild einer fremden Organisation wird nicht gefunden")
    @WithMockUser(username = "user@test.ch")
    void fremderAnlassIstNichtGefunden() throws Exception {
        UUID orgId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        when(organisationService.findeIdNachSlug("fc-test")).thenReturn(orgId);
        when(accessControl.kannOrgEditieren(eq(orgId), any())).thenReturn(true);
        when(eventService.findeViewNachOrgUndId(orgId, eventId))
                        .thenThrow(new ch.sponsorplatz.shared.exception.NotFoundException("Anlass nicht gefunden."));

        mockMvc.perform(multipart("/organisationen/fc-test/events/{eventId}/bild", eventId)
                                .file(new MockMultipartFile("datei", "bild.jpg", "image/jpeg", new byte[] {1, 2, 3}))
                                .with(csrf()))
                        .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Anlassbild kann ohne Bearbeitungsrecht nicht geändert werden")
    @WithMockUser(username = "user@test.ch")
    void bildAendernOhneRechtVerboten() throws Exception {
        UUID orgId = UUID.randomUUID();
        when(organisationService.findeIdNachSlug("fc-test")).thenReturn(orgId);
        when(accessControl.kannOrgEditieren(eq(orgId), any())).thenReturn(false);

        mockMvc.perform(multipart("/organisationen/fc-test/events/{eventId}/bild", UUID.randomUUID())
                                .file(new MockMultipartFile("datei", "bild.jpg", "image/jpeg", new byte[] {1, 2, 3}))
                                .with(csrf()))
                        .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Ungültiges Anlassbild führt mit verständlicher Meldung zurück zum Formular")
    @WithMockUser(username = "user@test.ch")
    void ungueltigesBildZeigtFormularMeldung() throws Exception {
        UUID orgId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        when(organisationService.findeIdNachSlug("fc-test")).thenReturn(orgId);
        when(accessControl.kannOrgEditieren(eq(orgId), any())).thenReturn(true);
        when(eventService.findeViewNachOrgUndId(orgId, eventId)).thenReturn(
                        new EventView(eventId, "Turnier", "turnier", null, "Bern",
                                java.time.LocalDate.now().plusDays(2), null, null, "Verein", "fc-test"));
        org.mockito.Mockito.doThrow(new IllegalArgumentException("ungültig"))
                        .when(eventService).speichereBild(eq(orgId), eq(eventId), any());

        mockMvc.perform(multipart("/organisationen/fc-test/events/{eventId}/bild", eventId)
                                .file(new MockMultipartFile("datei", "bild.svg", "image/svg+xml", new byte[] {1, 2, 3}))
                                .with(csrf()))
                        .andExpect(status().is3xxRedirection())
                        .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                                .redirectedUrl("/organisationen/fc-test/events/" + eventId + "/bearbeiten"))
                        .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash()
                                .attribute("fehlermeldung", "eventBild.fehler"));
    }

    @Test
    @DisplayName("Bild entfernen leitet fix zur Anlassbearbeitung weiter")
    @WithMockUser(username = "user@test.ch")
    void bildEntfernenLeitetFixZurBearbeitenSeite() throws Exception {
        UUID orgId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        when(organisationService.findeIdNachSlug("fc-test")).thenReturn(orgId);
        when(accessControl.kannOrgEditieren(eq(orgId), any())).thenReturn(true);
        when(eventService.findeViewNachOrgUndId(orgId, eventId)).thenReturn(
                        new EventView(eventId, "Turnier", "turnier", null, "Bern",
                                java.time.LocalDate.now().plusDays(2), null, null, "Verein", "fc-test"));

        mockMvc.perform(post("/organisationen/fc-test/events/{eventId}/bild", eventId)
                                .param("entfernen", "true")
                                .param("redirect", "https://example.test")
                                .with(csrf()))
                        .andExpect(status().is3xxRedirection())
                        .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                                .redirectedUrl("/organisationen/fc-test/events/" + eventId + "/bearbeiten"));
        org.mockito.Mockito.verify(eventService).loescheBild(orgId, eventId);
    }

    @Test
    @DisplayName("Anlassdatum wird im ISO-Format für type=date ausgegeben")
    @WithMockUser(username = "user@test.ch")
    void bearbeitenGibtDatumImIsoFormatAus() throws Exception {
        UUID orgId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        LocalDate datum = LocalDate.of(2027, 3, 30);
        EventView event = new EventView(eventId, "Turnier", "turnier", null, "Bern",
                datum, null, null, "Verein", "fc-test");
        when(organisationService.findeIdNachSlug("fc-test")).thenReturn(orgId);
        when(accessControl.kannOrgEditieren(eq(orgId), any())).thenReturn(true);
        when(eventService.findeViewNachOrgUndId(orgId, eventId)).thenReturn(event);
        when(eventService.findeViewsNachOrg(orgId)).thenReturn(List.of(event));
        when(organisationService.findeKopfNachSlug("fc-test"))
                .thenReturn(new OrganisationService.OrgKopf(orgId, "Verein"));
        when(medienAssetService.findeCoverUrl(EntityTyp.EVENT, eventId)).thenReturn(Optional.empty());

        mockMvc.perform(get("/organisationen/fc-test/events/{eventId}/bearbeiten", eventId))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "id=\"event-datum\" type=\"date\" required name=\"datum\" value=\"2027-03-30\"")));
    }

    @Test
    @DisplayName("Anlassbildvorschau bleibt bei einem Eingabefehler im Bearbeiten-Formular sichtbar")
    @WithMockUser(username = "user@test.ch")
    void bildvorschauBleibtBeiEingabefehlerErhalten() throws Exception {
        UUID orgId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        when(organisationService.findeIdNachSlug("fc-test")).thenReturn(orgId);
        when(accessControl.kannOrgEditieren(eq(orgId), any())).thenReturn(true);
        when(eventService.findeViewsNachOrg(orgId)).thenReturn(List.of());
        when(organisationService.findeKopfNachSlug("fc-test"))
                .thenReturn(new OrganisationService.OrgKopf(orgId, "Verein"));
        when(medienAssetService.findeCoverUrl(EntityTyp.EVENT, eventId))
                .thenReturn(Optional.of("/medien/" + UUID.randomUUID()));

        mockMvc.perform(post("/organisationen/fc-test/events/{eventId}/speichern", eventId)
                        .param("name", "Turnier")
                        .param("datum", "30.03.27")
                        .param("ort", "Bern")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "alt=\"Vorschau des Anlassbilds\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Bild entfernen")));
    }
}

