package ch.sponsorplatz.backup;

import ch.sponsorplatz.audit.AuditAktion;
import ch.sponsorplatz.audit.AuditService;
import ch.sponsorplatz.shared.storage.StorageService;
import ch.sponsorplatz.shared.storage.lokal.LokalerStorageService;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Unit-Tests für {@link DateiBackupRestoreService}.
 *
 * Test-IDs: DATEI-RESTORE-01..04 in {@code docs/bestand/specs/TESTSTRATEGIE.md}.
 */
@ExtendWith(MockitoExtension.class)
class DateiBackupRestoreServiceTest {

    @Mock private StorageService storageService;
    @Mock private AuditService auditService;
    @TempDir Path tempDir;

    private DateiBackupRestoreService service;

    @BeforeEach
    void setUp() {
        service = new DateiBackupRestoreService(storageService, auditService);
    }

    @Test
    @DisplayName("DATEI-RESTORE-01: leerer/null Input wird abgelehnt")
    void leererInputWirdAbgelehnt() {
        assertThatThrownBy(() -> service.restore(new byte[0], "admin"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("leer");
        assertThatThrownBy(() -> service.restore(null, "admin"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("DATEI-RESTORE-02: jeder ZIP-Entry landet via speichereBytes im Storage mit korrektem Content-Type")
    void restoreSchiebtJedenEintragWeiter() throws IOException {
        byte[] zipBytes = baueZip(
                eintrag("user/abc/logo.png", new byte[]{1, 2, 3}),
                eintrag("organisation/xyz/cover.jpg", new byte[]{4, 5}),
                eintrag("user/abc/notes.pdf", new byte[]{6}));

        DateiBackupRestoreService.RestoreReport report = service.restore(zipBytes, "admin@example.ch");

        assertThat(report.restored()).isEqualTo(3);
        assertThat(report.skipped()).isZero();

        ArgumentCaptor<String> contentTypeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> pfadCaptor = ArgumentCaptor.forClass(String.class);
        verify(storageService, org.mockito.Mockito.times(3))
                .speichereBytes(any(byte[].class), contentTypeCaptor.capture(), pfadCaptor.capture());

        assertThat(pfadCaptor.getAllValues()).containsExactly(
                "user/abc/logo.png", "organisation/xyz/cover.jpg", "user/abc/notes.pdf");
        // Content-Type-Heuristik via URLConnection.guessContentTypeFromName
        assertThat(contentTypeCaptor.getAllValues().get(0)).isEqualTo("image/png");
        assertThat(contentTypeCaptor.getAllValues().get(1)).isEqualTo("image/jpeg");
        assertThat(contentTypeCaptor.getAllValues().get(2)).isEqualTo("application/pdf");
    }

    @Test
    @DisplayName("DATEI-RESTORE-03: Path-Traversal-Entry ('..') wird übersprungen, nicht im Storage abgelegt")
    void pathTraversalEintragWirdGeskippt() throws IOException {
        byte[] zipBytes = baueZip(
                eintrag("../etc/passwd", new byte[]{99}),
                eintrag("user/abc/sauber.png", new byte[]{1}));

        DateiBackupRestoreService.RestoreReport report = service.restore(zipBytes, "admin");

        assertThat(report.restored()).isEqualTo(1);
        assertThat(report.skipped()).isEqualTo(1);
        verify(storageService).speichereBytes(any(byte[].class), any(String.class), eq("user/abc/sauber.png"));
        verify(storageService, never()).speichereBytes(any(byte[].class), any(String.class), eq("../etc/passwd"));
    }

    @Test
    @DisplayName("DATEI-RESTORE: zwei Punkte innerhalb eines Dateinamens sind erlaubt")
    void zweiPunkteImDateinamenWerdenNichtAlsPfadsegmentAbgelehnt() throws IOException {
        String dateipfad = "user/abc/report..old.png";
        byte[] zipBytes = baueZip(eintrag(dateipfad, new byte[] {1}));

        DateiBackupRestoreService.RestoreReport report = service.restore(zipBytes, "admin");

        assertThat(report.restored()).isEqualTo(1);
        assertThat(report.skipped()).isZero();
        verify(storageService).speichereBytes(any(byte[].class), eq("image/png"), eq(dateipfad));
    }

    @Test
    @DisplayName("DATEI-RESTORE: vom Storage abgelehnte Einträge werden ohne Pfad übersprungen")
    void vomStorageAbgelehnterEintragWirdUebersprungen() throws IOException {
        String abgelehnterPfad = "user/abc/abgelehnt.png";
        byte[] zipBytes = baueZip(
                eintrag(abgelehnterPfad, new byte[] {9}),
                eintrag("user/abc/sauber.png", new byte[] {1}));
        doThrow(new IllegalArgumentException("Abgelehnter Storage-Pfad: " + abgelehnterPfad))
                .when(storageService).speichereBytes(any(byte[].class), any(String.class), eq(abgelehnterPfad));
        Logger logger = (Logger) LoggerFactory.getLogger(DateiBackupRestoreService.class);
        ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        DateiBackupRestoreService.RestoreReport report;
        try {
            report = service.restore(zipBytes, "admin");
        } finally {
            logger.detachAppender(appender);
        }

        assertThat(report.restored()).isEqualTo(1);
        assertThat(report.skipped()).isEqualTo(1);
        verify(storageService).speichereBytes(any(byte[].class), any(String.class), eq("user/abc/sauber.png"));
        assertThat(appender.list)
                .anySatisfy(eintrag -> {
                    assertThat(eintrag.getLevel()).isEqualTo(Level.WARN);
                    assertThat(eintrag.getFormattedMessage()).doesNotContain(abgelehnterPfad);
                });
    }

    @Test
    @DisplayName("DATEI-RESTORE: absoluter Pfad wird übersprungen")
    void absoluterPfadWirdGeskippt() throws IOException {
        String absoluterPfad = tempDir.resolve("ausserhalb.png").toString();
        byte[] zipBytes = baueZip(
                eintrag(absoluterPfad, new byte[]{99}),
                eintrag("user/abc/sauber.png", new byte[]{1}));

        DateiBackupRestoreService.RestoreReport report = service.restore(zipBytes, "admin");

        assertThat(report.restored()).isEqualTo(1);
        assertThat(report.skipped()).isEqualTo(1);
        verify(storageService).speichereBytes(any(byte[].class), any(String.class), eq("user/abc/sauber.png"));
        verify(storageService, never()).speichereBytes(any(byte[].class), any(String.class), eq(absoluterPfad));
    }

    @Test
    @DisplayName("DATEI-RESTORE: ungültige Einträge schreiben nicht ausserhalb der Ablage")
    void restoreSchreibtUngueltigeEintraegeNichtAusserhalb() throws IOException {
        Path basis = tempDir.resolve("uploads");
        Path nachbar = tempDir.resolve("uploads-alt");
        Files.createDirectories(nachbar);
        Path ausserhalb = nachbar.resolve("marker.txt");
        Files.writeString(ausserhalb, "bleibt bestehen");
        DateiBackupRestoreService restore = new DateiBackupRestoreService(
                new LokalerStorageService(basis.toString()), auditService);
        byte[] zipBytes = baueZip(
                eintrag("../uploads-alt/marker.txt", new byte[]{99}),
                eintrag(ausserhalb.toString(), new byte[]{98}),
                eintrag("user/abc/sauber.png", new byte[]{1}));

        DateiBackupRestoreService.RestoreReport report = restore.restore(zipBytes, "admin");

        assertThat(report.restored()).isEqualTo(1);
        assertThat(report.skipped()).isEqualTo(2);
        assertThat(Files.readString(ausserhalb)).isEqualTo("bleibt bestehen");
        assertThat(Files.readAllBytes(basis.resolve("user/abc/sauber.png"))).containsExactly(1);
    }

    @Test
    @DisplayName("DATEI-RESTORE-04: Audit-Log enthält 'DATEI_BACKUP_RESTORED' mit ausgefuehrtVon")
    void protokolliertAudit() throws IOException {
        byte[] zipBytes = baueZip(eintrag("user/abc/x.png", new byte[]{1}));

        service.restore(zipBytes, "admin@example.ch");

        verify(auditService).protokolliere(
                eq(AuditAktion.DATEI_BACKUP_RESTORED),
                eq("admin@example.ch"),
                isNull(),
                eq("DATEI_BACKUP"),
                any(String.class));
    }

    // ── Helfer ────────────────────────────────────────────────────────────────

    private record Eintrag(String name, byte[] inhalt) {}

    private Eintrag eintrag(String name, byte[] inhalt) {
        return new Eintrag(name, inhalt);
    }

    private byte[] baueZip(Eintrag... eintraege) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (OutputStream o = out; ZipOutputStream zip = new ZipOutputStream(o)) {
            for (Eintrag e : eintraege) {
                zip.putNextEntry(new ZipEntry(e.name()));
                zip.write(e.inhalt());
                zip.closeEntry();
            }
        }
        return out.toByteArray();
    }
}
