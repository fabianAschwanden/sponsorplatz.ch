package ch.sponsorplatz.pilotanfrage.adapter.in.web;

import ch.sponsorplatz.benutzer.AppUserService;
import ch.sponsorplatz.benutzer.SponsorplatzUserDetailsService;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportDatei;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportDatensatz;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportErgebnis;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportService;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportVorschau;
import ch.sponsorplatz.pilotanfrage.domain.Einwilligung;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageBereich;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import ch.sponsorplatz.shared.config.SecurityConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(controllers = AdminPilotAnfrageImportController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("dev")
class AdminPilotAnfrageImportControllerTest {

    private static final Instant JETZT = Instant.parse("2026-12-27T09:00:00Z");

    @Autowired private MockMvc mockMvc;
    @MockitoBean private SponsorplatzUserDetailsService userDetailsService;
    @MockitoBean private AppUserService appUserService;
    @MockitoBean private PilotAnfrageImportParser parser;
    @MockitoBean private PilotAnfrageImportService importService;
    @MockitoBean private Clock clock;

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(JETZT);
    }

    @Test
    void anonymErhaeltLoginUndAndereRollenKeinenZugriff() throws Exception {
        mockMvc.perform(get("/admin/pilot-anfragen/import"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/admin/pilot-anfragen/import")
                        .with(user("moderator@example.org").roles("PLATFORM_MODERATOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void plattformAdminSiehtVorschauOhneKontaktangaben() throws Exception {
        UUID adminId = UUID.randomUUID();
        UUID vorschauId = UUID.randomUUID();
        PilotAnfrageImportDatei datei = new PilotAnfrageImportDatei(
                List.of(datensatz()),
                List.of());
        when(appUserService.findeOptionalIdNachEmail("admin@example.org")).thenReturn(Optional.of(adminId));
        when(parser.parse(any(byte[].class))).thenReturn(datei);
        when(importService.pruefe(adminId, datei)).thenReturn(
                new PilotAnfrageImportVorschau(vorschauId, 1, 0, 0, 0, List.of()));
        MockMultipartFile dateiUpload = new MockMultipartFile(
                "datei", "anmeldungen.json", "application/json", "[]".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/admin/pilot-anfragen/import/pruefen")
                        .file(dateiUpload)
                        .with(user("admin@example.org").roles("PLATFORM_ADMIN"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("pilotanfrage/admin-import"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(containsString("1")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(containsString("Ohne PLZ: 0")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.not(containsString("kontakt@example.org"))))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.not(containsString("Beispielkontakt"))));

        verify(importService).pruefe(adminId, datei);
    }

    @Test
    void dateiOhneJsonEndungWirdAbgewiesen() throws Exception {
        mockMvc.perform(multipart("/admin/pilot-anfragen/import/pruefen")
                        .file(new MockMultipartFile("datei", "anmeldungen.csv", "text/csv", "[]".getBytes()))
                        .with(user("admin@example.org").roles("PLATFORM_ADMIN"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("pilotanfrage/admin-import"));

        verifyNoInteractions(parser, importService);
    }

    @Test
    void dateiUeberEinemMiBWirdVorDemParsenAbgewiesen() throws Exception {
        mockMvc.perform(multipart("/admin/pilot-anfragen/import/pruefen")
                        .file(new MockMultipartFile(
                                "datei", "anmeldungen.json", "application/json", new byte[1024 * 1024 + 1]))
                        .with(user("admin@example.org").roles("PLATFORM_ADMIN"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("pilotanfrage/admin-import"));

        verifyNoInteractions(parser, importService);
    }

    @Test
    void doppelteUebernahmeEntnimmtVorschauUndZeigtHinweis() throws Exception {
        UUID adminId = UUID.randomUUID();
        UUID vorschauId = UUID.randomUUID();
        MockHttpSession session = pruefeVorschau(adminId, vorschauId);
        when(importService.uebernehme(adminId, new PilotAnfrageImportDatei(
                List.of(datensatz()), List.of()), false))
                .thenReturn(new PilotAnfrageImportErgebnis(1, 0, 0, 0));

        mockMvc.perform(post("/admin/pilot-anfragen/import/uebernehmen")
                        .session(session)
                        .param("vorschauId", vorschauId.toString())
                        .with(user("admin@example.org").roles("PLATFORM_ADMIN"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .redirectedUrl("/admin/pilot-anfragen"));

        mockMvc.perform(post("/admin/pilot-anfragen/import/uebernehmen")
                        .session(session)
                        .param("vorschauId", vorschauId.toString())
                        .with(user("admin@example.org").roles("PLATFORM_ADMIN"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .redirectedUrl("/admin/pilot-anfragen"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash()
                        .attribute("fehlermeldung", containsString("bereits übernommen oder ist abgelaufen")));

        verify(importService).uebernehme(
                org.mockito.ArgumentMatchers.eq(adminId),
                any(PilotAnfrageImportDatei.class),
                org.mockito.ArgumentMatchers.eq(false));
    }

    @Test
    void datenbankDublettenZeigenHinweisAufAbgelaufeneVorschau() throws Exception {
        UUID adminId = UUID.randomUUID();
        UUID vorschauId = UUID.randomUUID();
        MockHttpSession session = pruefeVorschau(adminId, vorschauId);
        when(importService.uebernehme(adminId, new PilotAnfrageImportDatei(
                List.of(datensatz()), List.of()), false))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        mockMvc.perform(post("/admin/pilot-anfragen/import/uebernehmen")
                        .session(session)
                        .param("vorschauId", vorschauId.toString())
                        .with(user("admin@example.org").roles("PLATFORM_ADMIN"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .redirectedUrl("/admin/pilot-anfragen"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash()
                        .attribute("fehlermeldung", containsString("bereits übernommen oder ist abgelaufen")));
    }

    @Test
    void verwerfenEntferntVorschauAusDerSession() throws Exception {
        UUID adminId = UUID.randomUUID();
        UUID vorschauId = UUID.randomUUID();
        MockHttpSession session = pruefeVorschau(adminId, vorschauId);

        mockMvc.perform(post("/admin/pilot-anfragen/import/verwerfen")
                        .session(session)
                        .param("vorschauId", vorschauId.toString())
                        .with(user("admin@example.org").roles("PLATFORM_ADMIN"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash()
                        .attribute("erfolgsMeldung", containsString("verworfen")));

        mockMvc.perform(get("/admin/pilot-anfragen/import")
                        .session(session)
                        .with(user("admin@example.org").roles("PLATFORM_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.not(containsString("name=\"vorschauId\""))));
    }

    @Test
    void abgelaufeneVorschauKannNichtUebernommenWerden() throws Exception {
        UUID adminId = UUID.randomUUID();
        UUID vorschauId = UUID.randomUUID();
        MockHttpSession session = pruefeVorschau(adminId, vorschauId);
        when(clock.instant()).thenReturn(JETZT.plus(Duration.ofMinutes(31)));

        mockMvc.perform(post("/admin/pilot-anfragen/import/uebernehmen")
                        .session(session)
                        .param("vorschauId", vorschauId.toString())
                        .with(user("admin@example.org").roles("PLATFORM_ADMIN"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .redirectedUrl("/admin/pilot-anfragen"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash()
                        .attribute("fehlermeldung", containsString("bereits übernommen oder ist abgelaufen")));

        verify(importService, never()).uebernehme(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    private MockHttpSession pruefeVorschau(UUID adminId, UUID vorschauId) throws Exception {
        PilotAnfrageImportDatei datei = new PilotAnfrageImportDatei(List.of(datensatz()), List.of());
        when(appUserService.findeOptionalIdNachEmail("admin@example.org")).thenReturn(Optional.of(adminId));
        when(parser.parse(any(byte[].class))).thenReturn(datei);
        when(importService.pruefe(adminId, datei)).thenReturn(
                new PilotAnfrageImportVorschau(vorschauId, 1, 0, 0, 0, List.of()));
        var ergebnis = mockMvc.perform(multipart("/admin/pilot-anfragen/import/pruefen")
                        .file(new MockMultipartFile(
                                "datei", "anmeldungen.json", "application/json", "[]".getBytes()))
                        .with(user("admin@example.org").roles("PLATFORM_ADMIN"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) ergebnis.getRequest().getSession(false);
    }

    @Test
    void vorschauZaehltAnfragenOhnePlz() throws Exception {
        UUID adminId = UUID.randomUUID();
        UUID vorschauId = UUID.randomUUID();
        when(appUserService.findeOptionalIdNachEmail("admin@example.org")).thenReturn(Optional.of(adminId));
        PilotAnfrageImportDatei datei = new PilotAnfrageImportDatei(List.of(datensatz()), List.of());
        when(parser.parse(any(byte[].class))).thenReturn(datei);
        when(importService.pruefe(adminId, datei)).thenReturn(
                new PilotAnfrageImportVorschau(vorschauId, 1, 0, 0, 1, List.of()));

        mockMvc.perform(multipart("/admin/pilot-anfragen/import/pruefen")
                        .file(new MockMultipartFile(
                                "datei", "anmeldungen.json", "application/json", "[]".getBytes()))
                        .with(user("admin@example.org").roles("PLATFORM_ADMIN"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(containsString("Ohne PLZ: 1")));
    }

    private PilotAnfrageImportDatensatz datensatz() {
        Instant zeitpunkt = Instant.parse("2026-12-01T10:00:00Z");
        PilotAnfrage anfrage = new PilotAnfrage(
                PilotAnfrageRolle.VEREIN,
                "Beispielorganisation",
                null,
                null,
                "8000",
                "Beispielort",
                "Beispiel",
                "Kontakt",
                "kontakt@example.org",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                zeitpunkt,
                zeitpunkt);
        return new PilotAnfrageImportDatensatz(
                "901",
                anfrage,
                new Einwilligung("PILOT_ANFRAGE", "Beispielwortlaut", zeitpunkt),
                false);
    }
}
