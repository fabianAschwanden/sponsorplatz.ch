package ch.sponsorplatz.backup;

import ch.sponsorplatz.audit.AuditAktion;
import ch.sponsorplatz.audit.AuditService;
import ch.sponsorplatz.projekt.MedienAsset;
import ch.sponsorplatz.projekt.MedienAssetRepository;
import ch.sponsorplatz.shared.storage.StorageObjectNotFoundException;
import ch.sponsorplatz.shared.storage.StorageOperationException;
import ch.sponsorplatz.shared.storage.StorageService;
import ch.sponsorplatz.shared.storage.lokal.LokalerStorageService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import java.util.stream.Stream;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit-Tests für {@link DateiBackupService}.
 *
 * Test-IDs: DATEI-BACKUP-01..05 in {@code docs/bestand/specs/TESTSTRATEGIE.md}.
 */
@ExtendWith(MockitoExtension.class)
class DateiBackupServiceTest {

    @Mock private MedienAssetRepository medienAssetRepository;
    @Mock private StorageService storageService;
    @Mock private AuditService auditService;

    private DateiBackupService service;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        service = new DateiBackupService(medienAssetRepository, storageService, auditService);
        ReflectionTestUtils.setField(service, "backupVerzeichnis", tempDir.toString());
    }

    @Test
    @DisplayName("DATEI-BACKUP-01: erstelleDateiBackup baut ZIP mit allen Asset-Bytes; Pfad = Storage-Key")
    void erstelltZipMitAllenAssets() throws IOException {
        MedienAsset a1 = asset("user/abc/logo.png", "image/png");
        MedienAsset a2 = asset("organisation/xyz/cover.jpg", "image/jpeg");
        when(medienAssetRepository.findAll()).thenReturn(List.of(a1, a2));
        when(storageService.ladeAlsResource("user/abc/logo.png"))
                .thenReturn(new ByteArrayResource(new byte[]{1, 2, 3}));
        when(storageService.ladeAlsResource("organisation/xyz/cover.jpg"))
                .thenReturn(new ByteArrayResource(new byte[]{4, 5, 6, 7}));

        Path zipPfad = service.erstelleDateiBackup().pfad().orElseThrow();

        assertThat(zipPfad.getFileName().toString())
                .startsWith("sponsorplatz_uploads_").endsWith(".zip");
        Map<String, byte[]> entries = leseZipEintraege(zipPfad);
        assertThat(entries).hasSize(2);
        assertThat(entries.get("user/abc/logo.png")).containsExactly(1, 2, 3);
        assertThat(entries.get("organisation/xyz/cover.jpg")).containsExactly(4, 5, 6, 7);
    }

    @Test
    @DisplayName("DATEI-BACKUP-02: orphaned Asset (Storage-404) wird übersprungen, Backup läuft weiter")
    void orphanWirdUebersprungen() throws IOException {
        MedienAsset live = asset("user/abc/echte.png", "image/png");
        MedienAsset orphan = asset("user/abc/weg.png", "image/png");
        when(medienAssetRepository.findAll()).thenReturn(List.of(live, orphan));
        when(storageService.ladeAlsResource("user/abc/echte.png"))
                .thenReturn(new ByteArrayResource(new byte[]{1}));
        when(storageService.ladeAlsResource("user/abc/weg.png"))
                .thenThrow(new StorageObjectNotFoundException());

        Path zipPfad = service.erstelleDateiBackup().pfad().orElseThrow();

        Map<String, byte[]> entries = leseZipEintraege(zipPfad);
        assertThat(entries).hasSize(1);
        assertThat(entries).containsKey("user/abc/echte.png");
        assertThat(entries).doesNotContainKey("user/abc/weg.png");
        org.mockito.ArgumentCaptor<String> detail = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(auditService).protokolliere(
                eq(AuditAktion.DATEI_BACKUP_ERSTELLT), eq("SYSTEM"), isNull(), eq("DATEI_BACKUP"), detail.capture());
        assertThat(detail.getValue()).contains("1 skipped");
    }

    @Test
    @DisplayName("Datei-Backup mit echter Ablage überspringt genau einen defekten Link")
    void echteAblageUeberspringtDefektenLinkUndEnthaeltGuteDatei() throws IOException {
        Path basis = tempDir.resolve("uploads");
        Files.createDirectories(basis);
        Files.write(basis.resolve("gut.png"), new byte[]{1, 2, 3});
        Files.createSymbolicLink(basis.resolve("privater-name.png"), tempDir.resolve("nicht-vorhanden"));
        LokalerStorageService echteAblage = new LokalerStorageService(basis.toString());
        DateiBackupService echtesBackup =
                new DateiBackupService(medienAssetRepository, echteAblage, auditService);
        Path backupVerzeichnis = tempDir.resolve("backups");
        ReflectionTestUtils.setField(echtesBackup, "backupVerzeichnis", backupVerzeichnis.toString());
        when(medienAssetRepository.findAll())
                .thenReturn(List.of(asset("gut.png", "image/png"), asset("privater-name.png", "image/png")));

        Path zipPfad = echtesBackup.erstelleDateiBackup().pfad().orElseThrow();

        Map<String, byte[]> eintraege = leseZipEintraege(zipPfad);
        assertThat(eintraege).hasSize(1);
        assertThat(eintraege.get("gut.png")).containsExactly(1, 2, 3);
        org.mockito.ArgumentCaptor<String> detail = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(auditService).protokolliere(
                eq(AuditAktion.DATEI_BACKUP_ERSTELLT), eq("SYSTEM"), isNull(), eq("DATEI_BACKUP"), detail.capture());
        assertThat(detail.getValue()).contains("1 inkl.", "1 skipped");
    }

    @Test
    @DisplayName("Datei-Backup scheitert, wenn der Basisordner der Ablage fehlt")
    void backupMitFehlendemBasisordnerScheitert() throws IOException {
        Path basis = tempDir.resolve("uploads");
        LokalerStorageService echteAblage = new LokalerStorageService(basis.toString());
        DateiBackupService echtesBackup =
                new DateiBackupService(medienAssetRepository, echteAblage, auditService);
        ReflectionTestUtils.setField(
                echtesBackup, "backupVerzeichnis", tempDir.resolve("backups").toString());
        when(medienAssetRepository.findAll()).thenReturn(List.of(asset("privater-name.png", "image/png")));
        Files.delete(basis);

        assertThatThrownBy(echtesBackup::erstelleDateiBackup)
                .isInstanceOf(StorageOperationException.class)
                .hasMessageContaining("sponsorplatz.storage.lokal.basis-pfad");

        org.mockito.Mockito.verifyNoInteractions(auditService);
    }

    @Test
    @DisplayName("Datei-Backup scheitert, wenn der Basisordner der Ablage nicht lesbar ist")
    void backupMitNichtLesbaremBasisordnerScheitert() throws IOException {
        Path basis = tempDir.resolve("uploads");
        LokalerStorageService echteAblage = new LokalerStorageService(basis.toString());
        DateiBackupService echtesBackup =
                new DateiBackupService(medienAssetRepository, echteAblage, auditService);
        ReflectionTestUtils.setField(
                echtesBackup, "backupVerzeichnis", tempDir.resolve("backups").toString());
        MedienAsset asset = new MedienAsset();
        asset.setStoragePfad("privater-name.png");
        when(medienAssetRepository.findAll()).thenReturn(List.of(asset));
        Set<PosixFilePermission> rechte = entzieheZugriff(basis);

        try {
            assertThatThrownBy(echtesBackup::erstelleDateiBackup)
                    .isInstanceOf(StorageOperationException.class)
                    .hasMessageContaining("Basisordner");
        } finally {
            Files.setPosixFilePermissions(basis, rechte);
        }
    }

    @Test
    @DisplayName("Abgebrochenes Datei-Backup wird entfernt, frühere Sicherungen bleiben erhalten")
    void abgebrochenesBackupWirdEntfernt() throws IOException {
        Path fruehereSicherung = tempDir.resolve("sponsorplatz_uploads_20260101_120000.zip");
        Files.writeString(fruehereSicherung, "bleibt bestehen");
        when(medienAssetRepository.findAll()).thenReturn(
                List.of(asset("gut.png", "image/png"), asset("abbruch.png", "image/png")));
        when(storageService.ladeAlsResource("gut.png"))
                .thenReturn(new ByteArrayResource(new byte[]{1, 2, 3}));
        when(storageService.ladeAlsResource("abbruch.png"))
                .thenReturn(new ByteArrayResource(new byte[0]) {
                    @Override
                    public java.io.InputStream getInputStream() throws IOException {
                        return new java.io.InputStream() {
                            @Override
                            public int read() throws IOException {
                                throw new IOException("Lesen abgebrochen");
                            }
                        };
                    }
                });

        assertThatThrownBy(service::erstelleDateiBackup)
                .isInstanceOf(StorageOperationException.class)
                .hasMessageContaining("Mediendatei konnte nicht gelesen werden");

        assertThat(service.listeDateiBackups()).containsExactly(fruehereSicherung);
        assertThat(Files.readString(fruehereSicherung)).isEqualTo("bleibt bestehen");
        try (Stream<Path> dateien = Files.list(tempDir)) {
            assertThat(dateien.map(pfad -> pfad.getFileName().toString()))
                    .containsExactly(fruehereSicherung.getFileName().toString());
        }
        org.mockito.Mockito.verifyNoInteractions(auditService);
    }

    @Test
    @DisplayName("Datei-Backup bricht ab, wenn der reservierte ZIP-Name vor dem Umbenennen belegt wird")
    void brichtBeiBelegtemZipNamenVorDemUmbenennenAb() throws IOException {
        when(medienAssetRepository.findAll()).thenReturn(List.of(asset("bild.png", "image/png")));
        when(storageService.ladeAlsResource("bild.png")).thenReturn(new ByteArrayResource(new byte[]{1, 2, 3}) {
            @Override
            public java.io.InputStream getInputStream() throws IOException {
                try (Stream<Path> dateien = Files.list(tempDir)) {
                    Path teilPfad = dateien
                            .filter(pfad -> pfad.getFileName().toString().endsWith(".zip.teil"))
                            .findFirst()
                            .orElseThrow();
                    String zipName = teilPfad.getFileName().toString()
                            .replaceFirst("\\.zip\\.teil$", ".zip");
                    Files.writeString(tempDir.resolve(zipName), "besteht bereits");
                }
                return super.getInputStream();
            }
        });

        assertThatThrownBy(service::erstelleDateiBackup)
                .isInstanceOf(java.nio.file.FileAlreadyExistsException.class);

        try (Stream<Path> dateien = Files.list(tempDir)) {
            List<Path> zips = dateien.filter(pfad -> pfad.getFileName().toString().endsWith(".zip")).toList();
            assertThat(zips).singleElement().satisfies(zip ->
                    assertThat(Files.readString(zip)).isEqualTo("besteht bereits"));
        }
    }

    @Test
    @DisplayName("12 gleichzeitige Aufrufer erstellen 240 eindeutige und lesbare Backups zur selben Uhrzeit")
    void gleichzeitigeBackupsSindEindeutigUndLesbar() throws Exception {
        int aufrufer = 12;
        int backupsProAufrufer = 20;
        int anzahlBackups = aufrufer * backupsProAufrufer;
        AtomicInteger naechstesAsset = new AtomicInteger();
        AtomicInteger aktiveAbfragen = new AtomicInteger();
        AtomicInteger maximaleGleichzeitigeAbfragen = new AtomicInteger();
        when(medienAssetRepository.findAll()).thenAnswer(aufruf -> {
            int aktiv = aktiveAbfragen.incrementAndGet();
            maximaleGleichzeitigeAbfragen.accumulateAndGet(aktiv, Math::max);
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(1));
            try {
                return List.of(asset("bild-" + naechstesAsset.getAndIncrement() + ".png", "image/png"));
            } finally {
                aktiveAbfragen.decrementAndGet();
            }
        });
        when(storageService.ladeAlsResource(anyString())).thenAnswer(aufruf ->
                new ByteArrayResource(aufruf.getArgument(0, String.class).getBytes(StandardCharsets.UTF_8)));
        DateiBackupService serviceMitFesterUhrzeit = new DateiBackupService(
                medienAssetRepository, storageService, auditService) {
            @Override
            String zeitstempelFuerBackup() {
                return "20261231_011826";
            }
        };
        ReflectionTestUtils.setField(serviceMitFesterUhrzeit, "backupVerzeichnis", tempDir.toString());
        CountDownLatch bereit = new CountDownLatch(aufrufer);
        CountDownLatch start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(aufrufer)) {
            List<java.util.concurrent.Future<List<Path>>> laeufe = new java.util.ArrayList<>();
            for (int nummer = 0; nummer < aufrufer; nummer++) {
                laeufe.add(executor.submit(() -> {
                    bereit.countDown();
                    if (!start.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Start der parallelen Backups ist fehlgeschlagen");
                    }
                    return java.util.stream.IntStream.range(0, backupsProAufrufer)
                            .mapToObj(index -> {
                                try {
                                    return serviceMitFesterUhrzeit.erstelleDateiBackup().pfad().orElseThrow();
                                } catch (IOException e) {
                                    throw new java.util.concurrent.CompletionException(e);
                                }
                            })
                            .toList();
                }));
            }
            assertThat(bereit.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            List<Path> ergebnisse = laeufe.stream()
                    .flatMap(lauf -> {
                        try {
                            return lauf.get(30, TimeUnit.SECONDS).stream();
                        } catch (Exception e) {
                            throw new java.util.concurrent.CompletionException(e);
                        }
                    })
                    .toList();

            assertThat(ergebnisse).hasSize(anzahlBackups);
            assertThat(ergebnisse).extracting(pfad -> pfad.getFileName().toString()).doesNotHaveDuplicates();
            assertThat(ergebnisse).allSatisfy(pfad ->
                    assertThat(pfad.getFileName().toString())
                            .matches("sponsorplatz_uploads_20261231_011826(?:_\\d+)?\\.zip"));
            assertThat(maximaleGleichzeitigeAbfragen).hasValue(1);
            assertThat(serviceMitFesterUhrzeit.listeDateiBackups()).hasSize(anzahlBackups);
            for (Path ergebnis : ergebnisse) {
                Map<String, byte[]> eintraege = leseZipEintraege(ergebnis);
                assertThat(eintraege).hasSize(1);
                String dateiname = eintraege.keySet().iterator().next();
                assertThat(eintraege.get(dateiname)).containsExactly(dateiname.getBytes(StandardCharsets.UTF_8));
            }
        } finally {
            start.countDown();
        }
    }

    @Test
    @DisplayName("Laufendes Datei-Backup erscheint erst nach dem Abschluss in der Liste")
    void laufendesBackupErscheintNichtInDerListe() throws Exception {
        CountDownLatch leseBegonnen = new CountDownLatch(1);
        CountDownLatch fortsetzen = new CountDownLatch(1);
        when(medienAssetRepository.findAll()).thenReturn(List.of(asset("bild.png", "image/png")));
        when(storageService.ladeAlsResource("bild.png")).thenReturn(new ByteArrayResource(new byte[]{1}) {
            @Override
            public java.io.InputStream getInputStream() throws IOException {
                leseBegonnen.countDown();
                try {
                    if (!fortsetzen.await(5, TimeUnit.SECONDS)) {
                        throw new IOException("Zeitüberschreitung im Test");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Test unterbrochen", e);
                }
                return super.getInputStream();
            }
        });

        try (var executor = Executors.newSingleThreadExecutor()) {
            var lauf = executor.submit(service::erstelleDateiBackup);
            assertThat(leseBegonnen.await(5, TimeUnit.SECONDS)).isTrue();

            assertThat(service.listeDateiBackups()).isEmpty();

            fortsetzen.countDown();
            assertThat(Files.exists(lauf.get(5, TimeUnit.SECONDS).pfad().orElseThrow())).isTrue();
        } finally {
            fortsetzen.countDown();
        }
    }

    @Test
    @DisplayName("Unfertige Datei-Backups älter als ein Tag werden beim nächsten Lauf entfernt")
    void entferntAlteUnfertigeBackupsBeimNaechstenLauf() throws IOException {
        Path alt = Files.writeString(tempDir.resolve("sponsorplatz_uploads_alt.zip.teil"), "unfertig");
        Path neu = Files.writeString(tempDir.resolve("sponsorplatz_uploads_neu.zip.teil"), "unfertig");
        Files.setLastModifiedTime(alt, FileTime.fromMillis(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(2)));
        when(medienAssetRepository.findAll()).thenReturn(List.of());

        service.erstelleDateiBackup();

        assertThat(alt).doesNotExist();
        assertThat(neu).exists();
    }

    @Test
    @DisplayName("Fehler beim Entfernen einer alten Teildatei verhindert kein neues Backup")
    void aufraeumfehlerVerhindertNeuesBackupNicht() throws IOException {
        Path alt = Files.writeString(tempDir.resolve("sponsorplatz_uploads_alt.zip.teil"), "unfertig");
        Files.setLastModifiedTime(alt, FileTime.fromMillis(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(2)));
        DateiBackupService serviceMitFehler = serviceMitAufraeumFehler(new IOException("Fehler"));
        when(medienAssetRepository.findAll()).thenReturn(List.of());

        DateiBackupService.DateiBackupErgebnis ergebnis = serviceMitFehler.erstelleDateiBackup();

        assertThat(ergebnis.pfad()).isPresent();
        assertThat(alt).exists();
    }

    @Test
    @DisplayName("Verschwundene alte Teildatei ist beim Aufräumen kein Fehler")
    void verschwundeneTeildateiIstKeinAufraeumfehler() throws IOException {
        Path alt = Files.writeString(tempDir.resolve("sponsorplatz_uploads_alt.zip.teil"), "unfertig");
        Files.setLastModifiedTime(alt, FileTime.fromMillis(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(2)));
        DateiBackupService serviceMitVerschwundenerDatei = serviceMitAufraeumFehler(
                new NoSuchFileException(alt.toString()), alt);
        when(medienAssetRepository.findAll()).thenReturn(List.of());

        DateiBackupService.DateiBackupErgebnis ergebnis = serviceMitVerschwundenerDatei.erstelleDateiBackup();

        assertThat(ergebnis.pfad()).isPresent();
        assertThat(alt).doesNotExist();
    }

    @Test
    @DisplayName("Datei-Backup mit ausschliesslich fehlenden Objekten wird nicht gespeichert")
    void backupMitNurUebersprungenenObjektenWirdNichtGespeichert() throws IOException {
        when(medienAssetRepository.findAll()).thenReturn(List.of(asset("fehlt.png", "image/png")));
        when(storageService.ladeAlsResource("fehlt.png"))
                .thenThrow(new StorageObjectNotFoundException());

        DateiBackupService.DateiBackupErgebnis ergebnis = service.erstelleDateiBackup();

        assertThat(ergebnis.enthalten()).isZero();
        assertThat(ergebnis.uebersprungen()).isEqualTo(1);
        assertThat(ergebnis.pfad()).isEmpty();
        assertThat(service.listeDateiBackups()).isEmpty();
        verify(auditService).protokolliere(
                eq("DATEI_BACKUP_FEHLGESCHLAGEN"), eq("SYSTEM"), isNull(), eq("DATEI_BACKUP"), any(String.class));
    }

    @Test
    @DisplayName("DATEI-BACKUP-03: Audit-Log enthält 'DATEI_BACKUP_ERSTELLT' mit Skip-Count")
    void protokolliertAudit() throws IOException {
        when(medienAssetRepository.findAll()).thenReturn(List.of());

        Path zipPfad = service.erstelleDateiBackup().pfad().orElseThrow();

        verify(auditService).protokolliere(
                eq(AuditAktion.DATEI_BACKUP_ERSTELLT),
                eq("SYSTEM"),
                isNull(),
                eq("DATEI_BACKUP"),
                any(String.class));
        assertThat(zipPfad).exists();
    }

    @Test
    @DisplayName("DATEI-BACKUP-04: listeDateiBackups gibt nur eigene ZIP-Dateien sortiert (neueste zuerst) zurück")
    void listeBackupsFiltertUndSortiert() throws IOException {
        Files.writeString(tempDir.resolve("sponsorplatz_uploads_20260518_120000.zip"), "x");
        Files.writeString(tempDir.resolve("sponsorplatz_uploads_20260519_120000.zip"), "y");
        Files.writeString(tempDir.resolve("sponsorplatz_backup_20260519_120000.sql"), "andere");
        Files.writeString(tempDir.resolve("notes.txt"), "noise");

        List<Path> liste = service.listeDateiBackups();

        assertThat(liste).hasSize(2);
        assertThat(liste.get(0).getFileName().toString()).isEqualTo("sponsorplatz_uploads_20260519_120000.zip");
        assertThat(liste.get(1).getFileName().toString()).isEqualTo("sponsorplatz_uploads_20260518_120000.zip");
    }

    @Test
    @DisplayName("DATEI-BACKUP-05: leseBackup + loescheBackup lehnen Path-Traversal + ungültige Namen ab")
    void leseLoescheValidiertDateinamen() {
        assertThatThrownBy(() -> service.leseDateiBackup("../etc/passwd"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.leseDateiBackup("ohne-praefix.zip"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.leseDateiBackup(""))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.loescheDateiBackup("sponsorplatz_uploads_x/../y.zip"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ── Helfer ────────────────────────────────────────────────────────────────

    private MedienAsset asset(String storagePfad, String contentType) {
        MedienAsset a = new MedienAsset();
        a.setId(java.util.UUID.randomUUID());
        a.setStoragePfad(storagePfad);
        a.setContentType(contentType);
        a.setDateiname(storagePfad.substring(storagePfad.lastIndexOf('/') + 1));
        return a;
    }

    private DateiBackupService serviceMitAufraeumFehler(IOException fehler) throws IOException {
        return serviceMitAufraeumFehler(fehler, null);
    }

    private DateiBackupService serviceMitAufraeumFehler(IOException fehler, Path vorFehlerEntfernen)
            throws IOException {
        DateiBackupService serviceMitFehler = new DateiBackupService(
                medienAssetRepository, storageService, auditService) {
            @Override
            void entferneAlteTeildatei(Path datei, Instant aelterAls) throws IOException {
                if (vorFehlerEntfernen != null) {
                    Files.deleteIfExists(vorFehlerEntfernen);
                }
                throw fehler;
            }
        };
        ReflectionTestUtils.setField(serviceMitFehler, "backupVerzeichnis", tempDir.toString());
        return serviceMitFehler;
    }

    private Map<String, byte[]> leseZipEintraege(Path zip) throws IOException {
        Map<String, byte[]> map = new HashMap<>();
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                map.put(entry.getName(), in.readAllBytes());
                in.closeEntry();
            }
        }
        return map;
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
}
