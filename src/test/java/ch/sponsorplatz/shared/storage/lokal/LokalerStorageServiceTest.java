package ch.sponsorplatz.shared.storage.lokal;

import ch.sponsorplatz.shared.storage.StorageObjectNotFoundException;
import ch.sponsorplatz.shared.storage.StorageOperationException;
import ch.sponsorplatz.shared.exception.GlobalExceptionHandler;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LokalerStorageServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void alleOperationenVerwerfenZieleImNachbarordner() throws IOException {
        Path basis = tempDir.resolve("uploads");
        Path nachbar = tempDir.resolve("uploads-alt");
        Files.createDirectories(nachbar);
        Path ausserhalb = nachbar.resolve("marker.txt");
        Files.writeString(ausserhalb, "bleibt bestehen");
        LokalerStorageService service = new LokalerStorageService(basis.toString());
        String pfad = "../uploads-alt/marker.txt";

        assertThatThrownBy(() -> service.speichere(
                new MockMultipartFile("datei", "bild.png", "image/png", new byte[]{1}), pfad))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.speichereBytes(new byte[]{2}, "image/png", pfad))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.ladeAlsResource(pfad))
                .isInstanceOf(StorageObjectNotFoundException.class);
        assertThatThrownBy(() -> service.loesche(pfad))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(Files.readString(ausserhalb)).isEqualTo("bleibt bestehen");
        assertOrdnerIstLeer(basis);
    }

    @Test
    void alleOperationenVerwerfenAbsolutePfade() throws IOException {
        Path basis = tempDir.resolve("uploads");
        Path ausserhalb = tempDir.resolve("ausserhalb.txt");
        Files.writeString(ausserhalb, "bleibt bestehen");
        LokalerStorageService service = new LokalerStorageService(basis.toString());
        String pfad = ausserhalb.toString();

        assertThatThrownBy(() -> service.speichere(
                new MockMultipartFile("datei", "bild.png", "image/png", new byte[]{1}), pfad))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.speichereBytes(new byte[]{2}, "image/png", pfad))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.ladeAlsResource(pfad))
                .isInstanceOf(StorageObjectNotFoundException.class);
        assertThatThrownBy(() -> service.loesche(pfad))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(Files.readString(ausserhalb)).isEqualTo("bleibt bestehen");
        assertOrdnerIstLeer(basis);
    }

    @Test
    void laedtUndLoeschtBereitsGespeichertePfade() throws IOException {
        Path basis = tempDir.resolve("uploads");
        String alterPfad = "projekt/5b91e885-6c8b-4651-9ae2-9582f508ad82/"
                + "0c6a93ae-1021-4de6-b0fb-0e9398fb5dc2-altes-bild.png";
        Path datei = basis.resolve(alterPfad);
        Files.createDirectories(datei.getParent());
        Files.write(datei, new byte[]{1, 2, 3});
        LokalerStorageService service = new LokalerStorageService(basis.toString());

        assertThat(service.ladeAlsResource(alterPfad).getContentAsByteArray())
                .containsExactly(1, 2, 3);

        service.loesche(alterPfad);

        assertThat(datei).doesNotExist();
    }

    @Test
    void verwirftDenBasisordnerSelbstUndPfadeMitRueckwaertssegment() throws IOException {
        Path basis = tempDir.resolve("uploads");
        LokalerStorageService service = new LokalerStorageService(basis.toString());

        assertThatThrownBy(() -> service.speichereBytes(new byte[]{1}, "image/png", "."))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.speichereBytes(new byte[]{1}, "image/png", "ordner/../bild.png"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(basis).isDirectory();
        assertOrdnerIstLeer(basis);
    }

    @Test
    void folgtKeinemSymbolischenLinkAusDerAblage() throws IOException {
        Path basis = tempDir.resolve("uploads");
        Path ausserhalb = tempDir.resolve("uploads-alt");
        Files.createDirectories(ausserhalb);
        Path marker = ausserhalb.resolve("marker.txt");
        Files.writeString(marker, "bleibt bestehen");
        LokalerStorageService service = new LokalerStorageService(basis.toString());
        Files.createSymbolicLink(basis.resolve("verweis"), ausserhalb);
        String pfad = "verweis/marker.txt";

        assertThatThrownBy(() -> service.speichereBytes(new byte[]{1}, "text/plain", pfad))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.ladeAlsResource(pfad))
                .isInstanceOf(StorageObjectNotFoundException.class);
        assertThatThrownBy(() -> service.loesche(pfad))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(Files.readString(marker)).isEqualTo("bleibt bestehen");
    }

    @Test
    void ioFehlerBeiLagepruefungIstEinServerfehler() throws IOException {
        Path basis = tempDir.resolve("uploads");
        LokalerStorageService service = new LokalerStorageService(basis.toString());
        String dateiname = "privater-name.png";
        String pfad = "verweis/" + dateiname;
        Files.createSymbolicLink(basis.resolve("verweis"), tempDir.resolve("nicht-vorhanden"));

        assertThatThrownBy(() -> service.speichereBytes(new byte[] {1}, "image/png", pfad))
                .isInstanceOf(StorageOperationException.class)
                .satisfies(fehler -> assertEnthaeltKeinenPfad(fehler, pfad));
        assertThatThrownBy(() -> service.loesche(pfad))
                .isInstanceOf(StorageOperationException.class)
                .satisfies(fehler -> assertEnthaeltKeinenPfad(fehler, pfad));
    }

    @Test
    void dateifehlerEnthaeltKeinenPfadInDerUrsache() throws IOException {
        Path basis = tempDir.resolve("uploads");
        LokalerStorageService service = new LokalerStorageService(basis.toString());
        String pfad = "privater-name.png";
        Path ziel = basis.resolve(pfad);
        Files.createDirectory(ziel);
        Files.writeString(ziel.resolve("unterordner-datei"), "Inhalt");

        assertThatThrownBy(() -> service.speichereBytes(new byte[] {1}, "image/png", pfad))
                .isInstanceOf(RuntimeException.class)
                .satisfies(fehler -> assertEnthaeltKeinenPfad(fehler, pfad));
        assertThatThrownBy(() -> service.loesche(pfad))
                .isInstanceOf(RuntimeException.class)
                .satisfies(fehler -> assertEnthaeltKeinenPfad(fehler, pfad));
    }

    @Test
    void ladenBeiNichtAufloesbaremSymbolischenLinkIstNichtGefunden() throws IOException {
        Path basis = tempDir.resolve("uploads");
        LokalerStorageService service = new LokalerStorageService(basis.toString());
        String pfad = "privater-name.png";
        Files.createSymbolicLink(basis.resolve(pfad), tempDir.resolve("nicht-vorhanden"));

        assertThatThrownBy(() -> service.ladeAlsResource(pfad))
                .isInstanceOf(StorageObjectNotFoundException.class)
                .satisfies(fehler -> assertEnthaeltKeinenPfad(fehler, basis.toString(), pfad));
    }

    @Test
    void ladenBeiSymbolischerLinkSchleifeIstNichtGefunden() throws IOException {
        Path basis = tempDir.resolve("uploads");
        LokalerStorageService service = new LokalerStorageService(basis.toString());
        Path ersterLink = basis.resolve("erster-link.png");
        Path zweiterLink = basis.resolve("zweiter-link.png");
        Files.createSymbolicLink(ersterLink, zweiterLink);
        Files.createSymbolicLink(zweiterLink, ersterLink);

        assertThatThrownBy(() -> service.ladeAlsResource(ersterLink.getFileName().toString()))
                .isInstanceOf(StorageObjectNotFoundException.class);
    }

    @Test
    void fehlenderBasisordnerIstEinServerfehler() throws IOException {
        Path basis = tempDir.resolve("uploads");
        LokalerStorageService service = new LokalerStorageService(basis.toString());
        Files.delete(basis);

        assertThatThrownBy(() -> service.ladeAlsResource("privater-name.png"))
                .isInstanceOf(StorageOperationException.class)
                .hasMessageContaining("sponsorplatz.storage.lokal.basis-pfad");
    }

    @Test
    void ladenVerweigertNichtLesbarenBasisordner() throws IOException {
        Path basis = tempDir.resolve("uploads");
        LokalerStorageService service = new LokalerStorageService(basis.toString());
        Set<PosixFilePermission> rechte = entzieheZugriff(basis);

        try {
            assertThatThrownBy(() -> service.ladeAlsResource("privater-name.png"))
                    .isInstanceOf(StorageOperationException.class)
                    .hasMessageContaining("Basisordner");
        } finally {
            Files.setPosixFilePermissions(basis, rechte);
        }
    }

    @Test
    void startfehlerNenntEinstellungDesBasisordners() throws IOException {
        Path basisAlsDatei = tempDir.resolve("kein-ordner");
        Files.writeString(basisAlsDatei, "nicht leer");

        assertThatThrownBy(() -> new LokalerStorageService(basisAlsDatei.resolve("uploads").toString()))
                .isInstanceOf(StorageOperationException.class)
                .hasMessageContaining("sponsorplatz.storage.lokal.basis-pfad");
    }

    @Test
    void fileSystemGrundWirdOhnePfadUebernommen() {
        StorageOperationException fehler =
                new StorageOperationException("Speichern fehlgeschlagen",
                        new FileSystemException("/privat/ablage/privater-name.png", null, "Input/output error"));

        assertThat(fehler).satisfies(ausnahme -> {
            assertThat(ausnahme.getMessage()).contains("Input/output error");
            assertThat(ausnahme.getMessage()).doesNotContain("/privat/ablage", "privater-name.png");
        });
    }

    @Test
    void fileSystemGrundMitPfadWirdWeggelassen() {
        StorageOperationException fehler =
                new StorageOperationException("Speichern fehlgeschlagen",
                        new FileSystemException("/privat/ablage/privater-name.png", null,
                                "Fehler bei /privat/ablage/privater-name.png"));

        assertThat(fehler).satisfies(ausnahme -> {
            assertThat(ausnahme.getMessage()).doesNotContain("/privat/ablage", "privater-name.png");
            assertThat(ausnahme.getMessage()).contains("FileSystemException");
        });
    }

    @Test
    void bekannteDateisystemgruendeUndEinfacheIOExceptionWerdenUebernommen() {
        for (String grund : Set.of(
                "Too many levels of symbolic links or unable to access attributes of symbolic link",
                "Not a directory",
                "Is a directory",
                "File name too long")) {
            String dateiname = grund.equals("File name too long") ? "file" : "privater-name.png";
            StorageOperationException fehler = new StorageOperationException(
                    "Speichern fehlgeschlagen",
                    new FileSystemException("/privat/ablage/" + dateiname, null, grund));

            assertThat(fehler.getMessage()).contains(grund).doesNotContain("/privat/ablage");
        }

        StorageOperationException vollerDatentraeger = new StorageOperationException(
                "Speichern fehlgeschlagen", new IOException("No space left on device"));
        assertThat(vollerDatentraeger.getMessage()).contains("No space left on device");
    }

    @Test
    void handlerProtokolliertKeinenAblagepfadAusDerUrsache() throws Throwable {
        Path basis = tempDir.resolve("uploads");
        LokalerStorageService service = new LokalerStorageService(basis.toString());
        String pfad = "privater-name.png";
        Files.createSymbolicLink(basis.resolve(pfad), tempDir.resolve("nicht-vorhanden"));
        Throwable fehler = org.assertj.core.api.Assertions.catchThrowable(
                () -> service.speichereBytes(new byte[] {1}, "image/png", pfad));
        Logger logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        try {
            new GlobalExceptionHandler().handleUnerwartet(fehler);
        } finally {
            logger.detachAppender(appender);
        }

        assertThat(appender.list)
                .singleElement()
                .satisfies(eintrag -> {
                    assertThat(eintrag.getFormattedMessage()).doesNotContain(basis.toString(), pfad);
                    assertThat(ThrowableProxyUtil.asString(eintrag.getThrowableProxy()))
                            .doesNotContain(basis.toString(), pfad);
                });
    }

    private void assertOrdnerIstLeer(Path ordner) throws IOException {
        try (DirectoryStream<Path> dateien = Files.newDirectoryStream(ordner)) {
            assertThat(dateien.iterator().hasNext()).isFalse();
        }
    }

    private Set<PosixFilePermission> entzieheZugriff(Path ordner) throws IOException {
        Assumptions.assumeTrue(
                Files.getFileStore(ordner).supportsFileAttributeView("posix"),
                "Dateisystem unterstützt keine POSIX-Rechte");
        Set<PosixFilePermission> rechte = Files.getPosixFilePermissions(ordner);
        Files.setPosixFilePermissions(ordner, Set.of());
        if (Files.isReadable(ordner)) {
            Files.setPosixFilePermissions(ordner, rechte);
            Assumptions.abort("Rechteprüfung wird vom Dateisystem ignoriert oder Test läuft als root");
        }
        return rechte;
    }

    private void assertEnthaeltKeinenPfad(Throwable fehler, String... pfade) {
        for (Throwable ursache = fehler; ursache != null; ursache = ursache.getCause()) {
            assertThat(ursache.toString()).doesNotContain(pfade);
        }
    }
}
