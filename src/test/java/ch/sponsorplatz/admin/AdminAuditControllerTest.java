package ch.sponsorplatz.admin;

import ch.sponsorplatz.audit.AuditService;
import ch.sponsorplatz.backup.BackupRestoreService;
import ch.sponsorplatz.backup.BackupService;
import ch.sponsorplatz.backup.DateiBackupRestoreService;
import ch.sponsorplatz.backup.DateiBackupService;
import ch.sponsorplatz.backup.DateiBackupService.DateiBackupErgebnis;
import ch.sponsorplatz.shared.storage.StorageOperationException;
import ch.sponsorplatz.benutzer.SponsorplatzUserDetailsService;
import ch.sponsorplatz.shared.config.SecurityConfig;
import ch.sponsorplatz.shared.exception.GlobalExceptionHandler;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.nio.file.FileSystemException;
import java.util.List;
import java.io.IOException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Controller-Tests für {@link AdminAuditController}.
 * Test-IDs: AAUDIT-01..08
 */
@WebMvcTest(controllers = AdminAuditController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("dev")
class AdminAuditControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuditService auditService;

    @MockitoBean
    private BackupService backupService;

    @MockitoBean
    private BackupRestoreService restoreService;

    @MockitoBean
    private DateiBackupService dateiBackupService;

    @MockitoBean
    private DateiBackupRestoreService dateiBackupRestoreService;

    @MockitoBean
    private SponsorplatzUserDetailsService userDetailsService;

    @Test
    @WithMockUser(roles = "PLATFORM_ADMIN")
    @DisplayName("AAUDIT-01: GET /admin/audit zeigt Audit-Log")
    void auditLog() throws Exception {
        when(auditService.letzteEintraegeViews()).thenReturn(List.of());

        mockMvc.perform(get("/admin/audit"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("auditLogs"))
                .andExpect(view().name("admin/audit"));
    }

    @Test
    @WithMockUser(roles = "PLATFORM_ADMIN")
    @DisplayName("AAUDIT-02: GET /admin/backups zeigt Backup-Liste")
    void backupListe() throws Exception {
        when(backupService.listeBackups()).thenReturn(List.of());

        mockMvc.perform(get("/admin/backups"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("backups"))
                .andExpect(view().name("admin/backups"));
    }

    @Test
    @WithMockUser(roles = "PLATFORM_ADMIN")
    @DisplayName("AAUDIT-03: POST /admin/backups/erstellen erstellt Backup")
    void backupErstellen() throws Exception {
        when(backupService.erstelleBackup()).thenReturn(Path.of("/tmp/backup.sql"));

        mockMvc.perform(post("/admin/backups/erstellen").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erfolgsMeldung"));

        verify(backupService).erstelleBackup();
    }

    @Test
    @WithMockUser(roles = "PLATFORM_ADMIN")
    @DisplayName("AAUDIT-04: GET /admin/backups/{dateiname}/download liefert SQL-Datei")
    void backupDownload() throws Exception {
        when(backupService.leseBackup("backup-2026.sql")).thenReturn("-- SQL".getBytes());

        mockMvc.perform(get("/admin/backups/{dateiname}/download", "backup-2026.sql"))
                .andExpect(status().isOk())
                .andExpect(header().exists("Content-Disposition"));
    }

    @Test
    @WithMockUser(roles = "PLATFORM_ADMIN")
    @DisplayName("AAUDIT-05: POST /admin/backups/{dateiname}/loeschen entfernt Backup")
    void backupLoeschen() throws Exception {
        mockMvc.perform(post("/admin/backups/{dateiname}/loeschen", "old.sql").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erfolgsMeldung"));

        verify(backupService).loescheBackup("old.sql");
    }

    @Test
    @WithMockUser(roles = "PLATFORM_ADMIN")
    @DisplayName("AAUDIT-06: POST /admin/backups/restore ohne RESTORE-Bestätigung → Fehler")
    void restoreOhneBestaetigung() throws Exception {
        MockMultipartFile datei = new MockMultipartFile("datei", "dump.sql",
                "application/sql", "-- SQL".getBytes());

        mockMvc.perform(multipart("/admin/backups/restore")
                        .file(datei)
                        .param("bestaetigung", "FALSCH")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("fehlermeldung"));
    }

    @Test
    @WithMockUser(roles = "PLATFORM_ADMIN")
    @DisplayName("AAUDIT-07: POST /admin/backups/restore mit RESTORE → Erfolg")
    void restoreMitBestaetigung() throws Exception {
        MockMultipartFile datei = new MockMultipartFile("datei", "dump.sql",
                "application/sql", "-- SQL RESTORE".getBytes());

        mockMvc.perform(multipart("/admin/backups/restore")
                        .file(datei)
                        .param("bestaetigung", "RESTORE")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erfolgsMeldung"));

        verify(restoreService).restore(any(), any());
    }

    @Test
    @WithMockUser
    @DisplayName("AAUDIT-08: Nicht-Admin bekommt 403")
    void nichtAdminVerboten() throws Exception {
        mockMvc.perform(get("/admin/audit"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "PLATFORM_ADMIN")
    void dateiBackupMeldetEnthalteneUndUebersprungeneEintraegeInAllenSprachen() throws Exception {
        when(dateiBackupService.erstelleDateiBackup())
                .thenReturn(new DateiBackupErgebnis(Optional.of(Path.of("backup.zip")), 2, 1));

        for (String[] spracheUndText : new String[][]{
                {"de", "2 Dateien enthalten, 1 Eintrag übersprungen"},
                {"en", "2 files included, 1 entry skipped"},
                {"fr", "2 fichiers inclus, 1 entrée ignorée"},
                {"it", "2 file inclusi, 1 voce ignorata"}}) {
            mockMvc.perform(post("/admin/datei-backups/erstellen")
                            .param("lang", spracheUndText[0])
                            .with(csrf()))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(flash().attributeExists("erfolgsMeldung"))
                    .andExpect(result -> assertThat(result.getFlashMap().get("erfolgsMeldung").toString())
                            .contains(spracheUndText[1]));
        }
    }

    @Test
    @WithMockUser(roles = "PLATFORM_ADMIN")
    void dateiBackupMeldungenVerwendenInAllenSprachenDieRichtigeEinzahl() throws Exception {
        when(dateiBackupService.erstelleDateiBackup())
                .thenReturn(new DateiBackupErgebnis(Optional.of(Path.of("backup.zip")), 1, 1));

        for (String[] spracheUndText : new String[][]{
                {"de", "1 Datei enthalten, 1 Eintrag übersprungen"},
                {"en", "1 file included, 1 entry skipped"},
                {"fr", "1 fichier inclus, 1 entrée ignorée"},
                {"it", "1 file incluso, 1 voce ignorata"}}) {
            mockMvc.perform(post("/admin/datei-backups/erstellen")
                            .param("lang", spracheUndText[0])
                            .with(csrf()))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(flash().attribute("erfolgsMeldung",
                            org.hamcrest.Matchers.containsString(spracheUndText[1])));
        }
    }

    @Test
    @WithMockUser(roles = "PLATFORM_ADMIN")
    void dateiBackupZaehlerTexteSindBeiNullEinsUndZweiInAllenSprachenRichtig() throws Exception {
        for (int anzahl : List.of(0, 1, 2)) {
            when(dateiBackupService.erstelleDateiBackup())
                    .thenReturn(new DateiBackupErgebnis(Optional.of(Path.of("backup.zip")), anzahl, anzahl));
            for (String[] spracheUndText : new String[][]{
                    {"de", anzahl + (anzahl == 1 ? " Datei enthalten, 1 Eintrag übersprungen"
                            : " Dateien enthalten, " + anzahl + " Einträge übersprungen")},
                    {"en", anzahl + (anzahl == 1 ? " file included, 1 entry skipped"
                            : " files included, " + anzahl + " entries skipped")},
                    {"fr", anzahl + (anzahl == 1 ? " fichier inclus, 1 entrée ignorée"
                            : anzahl == 0 ? " fichier inclus, 0 entrée ignorée"
                            : " fichiers inclus, " + anzahl + " entrées ignorées")},
                    {"it", anzahl + (anzahl == 1 ? " file incluso, 1 voce ignorata"
                            : " file inclusi, " + anzahl + " voci ignorate")}}) {
                mockMvc.perform(post("/admin/datei-backups/erstellen")
                                .param("lang", spracheUndText[0])
                                .with(csrf()))
                        .andExpect(status().is3xxRedirection())
                        .andExpect(flash().attribute("erfolgsMeldung",
                                org.hamcrest.Matchers.containsString(spracheUndText[1])));
            }
        }
    }

    @Test
    @WithMockUser(roles = "PLATFORM_ADMIN")
    void dateiBackupMitNurUebersprungenenEintraegenMeldetFehlerInAllenSprachen() throws Exception {
        when(dateiBackupService.erstelleDateiBackup())
                .thenReturn(new DateiBackupErgebnis(Optional.empty(), 0, 2));

        for (String[] spracheUndText : new String[][]{
                {"de", "2 Einträge wurden übersprungen"},
                {"en", "All 2 entries were skipped"},
                {"fr", "2 entrées ont toutes été ignorées"},
                {"it", "tutte e 2 le voci sono state ignorate"}}) {
            mockMvc.perform(post("/admin/datei-backups/erstellen")
                            .param("lang", spracheUndText[0])
                            .with(csrf()))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(flash().attributeExists("fehlermeldung"))
                    .andExpect(result -> {
                        assertThat(result.getFlashMap().containsKey("erfolgsMeldung")).isFalse();
                        assertThat(result.getFlashMap().get("fehlermeldung").toString())
                                .contains(spracheUndText[1]);
                    });
        }
    }

    @Test
    @WithMockUser(roles = "PLATFORM_ADMIN")
    void dateiBackupMitEinemUebersprungenenEintragVerwendetDieEinzahl() throws Exception {
        when(dateiBackupService.erstelleDateiBackup())
                .thenReturn(new DateiBackupErgebnis(Optional.empty(), 0, 1));

        for (String[] spracheUndText : new String[][]{
                {"de", "1 Eintrag wurde übersprungen"},
                {"en", "1 entry was skipped"},
                {"fr", "une entrée a été ignorée"},
                {"it", "1 voce è stata ignorata"}}) {
            mockMvc.perform(post("/admin/datei-backups/erstellen")
                            .param("lang", spracheUndText[0])
                            .with(csrf()))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(flash().attribute("fehlermeldung",
                            org.hamcrest.Matchers.containsString(spracheUndText[1])));
        }
    }

    @Test
    @WithMockUser(roles = "PLATFORM_ADMIN")
    void dateiBackupFehlerMeldetKeinenAusnahmetextUndKeinenDateinamen() throws Exception {
        when(dateiBackupService.erstelleDateiBackup())
                .thenThrow(new IOException("Fehler bei /private/uploads/geheime-datei.png"));

        Logger logger = (Logger) LoggerFactory.getLogger(AdminAuditController.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            for (String[] spracheUndText : new String[][]{
                    {"de", "Datei-Backup konnte nicht erstellt werden. Bitte versucht es später erneut."},
                    {"en", "File backup could not be created. Please try again later."},
                    {"fr", "La sauvegarde des fichiers n’a pas pu être créée. Réessayez plus tard."},
                    {"it", "Il backup dei file non è stato creato. Riprova più tardi."}}) {
                mockMvc.perform(post("/admin/datei-backups/erstellen")
                                .param("lang", spracheUndText[0])
                                .with(csrf()))
                        .andExpect(status().is3xxRedirection())
                        .andExpect(flash().attribute("fehlermeldung", spracheUndText[1]))
                        .andExpect(result -> assertThat(result.getFlashMap().get("fehlermeldung").toString())
                                .doesNotContain("/private/uploads", "geheime-datei.png"));
            }
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
        assertThat(appender.list).hasSize(4).allSatisfy(eintrag ->
                assertThat(eintrag.getFormattedMessage())
                        .contains("Sicherungsordner", "sponsorplatz.backup.verzeichnis", "IOException")
                        .doesNotContain("/private/uploads", "geheime-datei.png"));
    }

    @Test
    @WithMockUser(roles = "PLATFORM_ADMIN")
    void dateiBackupProtokolliertMedienablageUndErlaubtenSystemgrund() throws Exception {
        when(dateiBackupService.erstelleDateiBackup()).thenThrow(new StorageOperationException(
                "Datei konnte nicht gelesen werden",
                new FileSystemException("/private/uploads/geheimer-name.png", null, "Permission denied")));

        Logger logger = (Logger) LoggerFactory.getLogger(AdminAuditController.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            mockMvc.perform(post("/admin/datei-backups/erstellen").with(csrf()))
                    .andExpect(status().is3xxRedirection());
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }

        assertThat(appender.list).singleElement().satisfies(eintrag ->
                assertThat(eintrag.getFormattedMessage())
                        .contains("Medienablage", "StorageOperationException", "Permission denied")
                        .doesNotContain("/private/uploads", "geheimer-name.png"));
    }

    @Test
    @WithMockUser(roles = "PLATFORM_ADMIN")
    void dateiBackupProtokolliertAndereFehlerNurMitKlasseOhneOrtOderPfad() throws Exception {
        when(dateiBackupService.erstelleDateiBackup())
                .thenThrow(new DataAccessResourceFailureException(
                        "Fehler in /private/db/geheime-daten", new IOException("details")));

        Logger logger = (Logger) LoggerFactory.getLogger(AdminAuditController.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            mockMvc.perform(post("/admin/datei-backups/erstellen").with(csrf()))
                    .andExpect(status().is3xxRedirection());
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }

        assertThat(appender.list).singleElement().satisfies(eintrag ->
                assertThat(eintrag.getFormattedMessage())
                        .isEqualTo("Datei-Backup fehlgeschlagen: DataAccessResourceFailureException")
                        .doesNotContain("Sicherungsordner", "Medienablage", "sponsorplatz.backup.verzeichnis",
                                "/private/db", "geheime-daten", "details"));
    }

    @Test
    @WithMockUser(roles = "PLATFORM_ADMIN")
    void dateiBackupProtokolliertErlaubtenSystemgrundDesSicherungsordners() throws Exception {
        when(dateiBackupService.erstelleDateiBackup()).thenThrow(new IOException("No space left on device"));

        Logger logger = (Logger) LoggerFactory.getLogger(AdminAuditController.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            mockMvc.perform(post("/admin/datei-backups/erstellen").with(csrf()))
                    .andExpect(status().is3xxRedirection());
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }

        assertThat(appender.list).singleElement().satisfies(eintrag ->
                assertThat(eintrag.getFormattedMessage())
                        .contains("Sicherungsordner", "sponsorplatz.backup.verzeichnis",
                                "IOException: No space left on device"));
    }
}

