package ch.sponsorplatz.pilotanfrage.adapter.in.web;

import ch.sponsorplatz.benutzer.AppUserService;
import ch.sponsorplatz.benutzer.SponsorplatzUserDetailsService;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportDatei;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportDatensatz;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportService;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportVorschau;
import ch.sponsorplatz.pilotanfrage.domain.Einwilligung;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import ch.sponsorplatz.shared.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(controllers = AdminPilotAnfrageImportController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("dev")
class AdminPilotAnfrageImportControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private SponsorplatzUserDetailsService userDetailsService;
    @MockitoBean private AppUserService appUserService;
    @MockitoBean private PilotAnfrageImportParser parser;
    @MockitoBean private PilotAnfrageImportService importService;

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
                new PilotAnfrageImportVorschau(vorschauId, 1, 0, 0, List.of()));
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
