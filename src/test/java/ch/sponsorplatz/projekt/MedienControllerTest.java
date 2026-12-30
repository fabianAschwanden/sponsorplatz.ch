package ch.sponsorplatz.projekt;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import ch.sponsorplatz.shared.config.SecurityConfig;
import ch.sponsorplatz.organisation.AccessControl;
import ch.sponsorplatz.organisation.OrganisationService;
import ch.sponsorplatz.benutzer.SponsorplatzUserDetailsService;
import ch.sponsorplatz.shared.storage.StorageObjectNotFoundException;
import ch.sponsorplatz.shared.storage.StorageService;

@WebMvcTest(controllers = MedienController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("dev")
class MedienControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MedienAssetService medienAssetService;
    @MockitoBean
    private StorageService storageService;
    @MockitoBean
    private ProjektService projektService;
    @MockitoBean
    private EventService eventService;
    @MockitoBean
    private OrganisationService organisationService;
    @MockitoBean
    private AccessControl accessControl;
    @MockitoBean
    private ch.sponsorplatz.benutzer.AppUserService appUserService;
    @MockitoBean
    private SponsorplatzUserDetailsService userDetailsService;

    /** MA-07: GET /medien/{id} liefert Bild mit korrektem Content-Type. */
    @Test
    void ausliefernGibtBildMitContentType() throws Exception {
        UUID id = UUID.randomUUID();
        when(medienAssetService.findeAuslieferungsSnapshot(id))
                .thenReturn(new MedienAssetService.AuslieferungsSnapshot(
                        "user/123/bild.png", "image/png", "bild.png", EntityTyp.USER, UUID.randomUUID()));
        when(storageService.ladeAlsResource("user/123/bild.png"))
                .thenReturn(new ByteArrayResource(new byte[] { 1, 2, 3 }));

        mockMvc.perform(get("/medien/{id}", id))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("Cache-Control", "public, max-age=86400"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                // Raster-Bild wird inline ausgeliefert
                .andExpect(header().string("Content-Disposition", "inline"));
    }

    /**
     * MA-07b: SVG wird als attachment ausgeliefert (XSS-Schutz). Inline würde ein
     * SVG mit eingebettetem &lt;script&gt; beim direkten URL-Aufruf im Plattform-
     * Origin ausgeführt — die globale CSP erlaubt 'script-src self unsafe-inline'.
     * Als attachment lädt der direkte Aufruf herunter; '&lt;img src&gt;' rendert
     * trotzdem (Content-Disposition gilt nicht für Subresources).
     */
    @Test
    void ausliefernSvgAlsAttachment() throws Exception {
        UUID id = UUID.randomUUID();
        when(medienAssetService.findeAuslieferungsSnapshot(id))
                .thenReturn(new MedienAssetService.AuslieferungsSnapshot(
                        "user/9/logo.svg", "image/svg+xml", "logo.svg", EntityTyp.USER, UUID.randomUUID()));
        when(storageService.ladeAlsResource("user/9/logo.svg"))
                .thenReturn(new ByteArrayResource(new byte[] { 1, 2, 3 }));

        mockMvc.perform(get("/medien/{id}", id))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/svg+xml"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("attachment")));
    }

    /** MA-08: GET /medien/{id} mit unbekannter ID → 404. */
    @Test
    void ausliefernUnbekannteIdGibt404() throws Exception {
        UUID id = UUID.randomUUID();
        when(medienAssetService.findeAuslieferungsSnapshot(id))
                .thenThrow(new ch.sponsorplatz.shared.exception.NotFoundException("nicht gefunden"));

        mockMvc.perform(get("/medien/{id}", id))
                .andExpect(status().isNotFound());
    }

    /**
     * MA-09: Orphaned MedienAsset — DB-Snapshot existiert, Storage-Objekt fehlt.
     * Controller darf nicht 500 werfen, sondern 404 zurückgeben.
     */
    @Test
    void ausliefernOrphanGibt404StattRuntime() throws Exception {
        UUID id = UUID.randomUUID();
        when(medienAssetService.findeAuslieferungsSnapshot(id))
                .thenReturn(new MedienAssetService.AuslieferungsSnapshot(
                        "user/abc/orphan.png", "image/png", "orphan.png", EntityTyp.USER, UUID.randomUUID()));
        when(storageService.ladeAlsResource("user/abc/orphan.png"))
                .thenThrow(new StorageObjectNotFoundException("user/abc/orphan.png"));

        mockMvc.perform(get("/medien/{id}", id))
                .andExpect(status().isNotFound());
    }

    @Test
    void ungeprueftesOrganisationslogoIstFuerFremdeNichtSichtbar() throws Exception {
        UUID id = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        when(medienAssetService.findeAuslieferungsSnapshot(id))
                .thenReturn(new MedienAssetService.AuslieferungsSnapshot(
                        "organisation/" + orgId + "/logo.png", "image/png", "logo.png",
                        EntityTyp.ORGANISATION, orgId));
        when(organisationService.findeSlugNachId(orgId)).thenReturn(java.util.Optional.of("pending-org"));
        when(accessControl.kannOrgSehenNachSlug("pending-org", null)).thenReturn(false);

        mockMvc.perform(get("/medien/{id}", id))
                .andExpect(status().isNotFound());
    }

    @Test
    void eventbildIstFuerOeffentlichSichtbareOrganisationSichtbar() throws Exception {
        UUID id = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        when(medienAssetService.findeAuslieferungsSnapshot(id))
                .thenReturn(new MedienAssetService.AuslieferungsSnapshot(
                        "event/" + eventId + "/bild.jpg", "image/jpeg", "bild.jpg", EntityTyp.EVENT, eventId));
        when(eventService.findeOrgIdNachEventId(eventId)).thenReturn(java.util.Optional.of(orgId));
        when(organisationService.findeSlugNachId(orgId))
                .thenReturn(java.util.Optional.of("verein"));
        when(accessControl.kannOrgSehenNachSlug(
                org.mockito.ArgumentMatchers.eq("verein"),
                org.mockito.ArgumentMatchers.nullable(org.springframework.security.core.Authentication.class)))
                .thenReturn(true);
        when(storageService.ladeAlsResource(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(new ByteArrayResource(new byte[] {1, 2, 3}));

        mockMvc.perform(get("/medien/{id}", id))
                .andExpect(status().isOk());
    }

    @Test
    void eventbildIstFuerMitgliedDerOrganisationSichtbar() throws Exception {
        UUID id = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        when(medienAssetService.findeAuslieferungsSnapshot(id))
                .thenReturn(new MedienAssetService.AuslieferungsSnapshot(
                        "event/" + eventId + "/bild.jpg", "image/jpeg", "bild.jpg", EntityTyp.EVENT, eventId));
        when(eventService.findeOrgIdNachEventId(eventId)).thenReturn(java.util.Optional.of(orgId));
        when(organisationService.findeSlugNachId(orgId)).thenReturn(java.util.Optional.of("verein"));
        when(accessControl.kannOrgSehenNachSlug(
                org.mockito.ArgumentMatchers.eq("verein"),
                org.mockito.ArgumentMatchers.argThat(auth -> auth != null
                        && "mitglied@example.test".equals(auth.getName()))))
                .thenReturn(true);
        when(storageService.ladeAlsResource("event/" + eventId + "/bild.jpg"))
                .thenReturn(new ByteArrayResource(new byte[] {1, 2, 3}));

        mockMvc.perform(get("/medien/{id}", id).with(user("mitglied@example.test")))
                .andExpect(status().isOk());
    }

    @Test
    void eventbildIstFuerNichtSichtbareOrganisationNichtSichtbar() throws Exception {
        UUID id = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        when(medienAssetService.findeAuslieferungsSnapshot(id))
                .thenReturn(new MedienAssetService.AuslieferungsSnapshot(
                        "event/" + eventId + "/bild.jpg", "image/jpeg", "bild.jpg", EntityTyp.EVENT, eventId));
        when(eventService.findeOrgIdNachEventId(eventId)).thenReturn(java.util.Optional.of(orgId));
        when(organisationService.findeSlugNachId(orgId)).thenReturn(java.util.Optional.of("verein"));
        when(accessControl.kannOrgSehenNachSlug("verein", null)).thenReturn(false);

        mockMvc.perform(get("/medien/{id}", id))
                .andExpect(status().isNotFound());
    }

    @Test
    @org.springframework.security.test.context.support.WithMockUser
    void eventbildLoeschenVerlangtBearbeitungsrechtDerOrganisation() throws Exception {
        UUID id = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        when(medienAssetService.findeBerechtigungsSnapshot(id))
                .thenReturn(new MedienAssetService.BerechtigungsSnapshot(EntityTyp.EVENT, eventId));
        when(eventService.findeOrgIdNachEventId(eventId)).thenReturn(java.util.Optional.of(orgId));
        when(organisationService.findeSlugNachId(orgId)).thenReturn(java.util.Optional.of("verein"));
        when(accessControl.kannOrgEditierenNachSlug(
                org.mockito.ArgumentMatchers.eq("verein"), org.mockito.ArgumentMatchers.any()))
                .thenReturn(false);

        mockMvc.perform(post("/medien/{id}/loeschen", id).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @org.springframework.security.test.context.support.WithMockUser
    void eventbildLoeschenMitBearbeitungsrechtIstErlaubt() throws Exception {
        UUID id = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        when(medienAssetService.findeBerechtigungsSnapshot(id))
                .thenReturn(new MedienAssetService.BerechtigungsSnapshot(EntityTyp.EVENT, eventId));
        when(eventService.findeOrgIdNachEventId(eventId)).thenReturn(java.util.Optional.of(orgId));
        when(organisationService.findeSlugNachId(orgId)).thenReturn(java.util.Optional.of("verein"));
        when(accessControl.kannOrgEditierenNachSlug(
                org.mockito.ArgumentMatchers.eq("verein"), org.mockito.ArgumentMatchers.any()))
                .thenReturn(true);

        mockMvc.perform(post("/medien/{id}/loeschen", id).with(csrf()))
                .andExpect(status().is3xxRedirection());
        org.mockito.Mockito.verify(medienAssetService).loesche(id);
    }
}
