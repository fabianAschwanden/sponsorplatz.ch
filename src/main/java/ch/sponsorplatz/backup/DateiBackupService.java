package ch.sponsorplatz.backup;

import ch.sponsorplatz.audit.AuditAktion;
import ch.sponsorplatz.audit.AuditService;
import ch.sponsorplatz.projekt.MedienAsset;
import ch.sponsorplatz.projekt.MedienAssetRepository;
import ch.sponsorplatz.shared.storage.StorageObjectNotFoundException;
import ch.sponsorplatz.shared.storage.StorageOperationException;
import ch.sponsorplatz.shared.storage.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Erstellt + verwaltet Backups der Medien-Dateien aus {@link StorageService}.
 *
 * <p>Format: ZIP-Archiv unter {@code <backup-verzeichnis>/sponsorplatz_uploads_<ts>.zip}.
 * Jede {@link MedienAsset}-Zeile wird durchgegangen, die referenzierte Datei via
 * {@code storageService.ladeAlsResource(asset.storagePfad)} gezogen und unter
 * exakt diesem Pfad als ZIP-Entry abgelegt. Orphaned Assets
 * (Storage-Objekt fehlt) werden geloggt und übersprungen — der Backup wird
 * nicht abgebrochen.
 *
 * <p>Der Restore liegt im Paralleldienst {@link DateiBackupRestoreService}.
 */
@Service
public class DateiBackupService {

    private static final Logger log = LoggerFactory.getLogger(DateiBackupService.class);
    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final String DATEI_PRAEFIX = "sponsorplatz_uploads_";
    private static final String SUFFIX = ".zip";
    private static final String TEIL_SUFFIX = ".zip.teil";
    private static final Duration UNFERTIGES_BACKUP_MAX_ALTER = Duration.ofDays(1);

    private final MedienAssetRepository medienAssetRepository;
    private final StorageService storageService;
    private final AuditService auditService;

    @Value("${sponsorplatz.backup.verzeichnis:./backups}")
    private String backupVerzeichnis;

    public DateiBackupService(MedienAssetRepository medienAssetRepository,
                              StorageService storageService,
                              AuditService auditService) {
        this.medienAssetRepository = medienAssetRepository;
        this.storageService = storageService;
        this.auditService = auditService;
    }

    /**
     * Erstellt ein ZIP-Backup aller im DB-Index referenzierten Storage-Objekte.
     * Bricht nicht ab, wenn einzelne Objekte fehlen — die werden im Audit-Log
     * dokumentiert.
     * Die Anwendung läuft in genau einem Prozess.
     *
     * @return Ergebnis mit dem Pfad der ZIP-Datei oder ohne Pfad, wenn alle Objekte übersprungen wurden
     */
    public synchronized DateiBackupErgebnis erstelleDateiBackup() throws IOException {
        Path verzeichnis = Paths.get(backupVerzeichnis);
        Files.createDirectories(verzeichnis);
        bereinigeUnfertigeBackups(verzeichnis);

        List<MedienAsset> assets = medienAssetRepository.findAll();
        String timestamp = zeitstempelFuerBackup();
        DateiBackupPfade backupPfade = reserviereBackupPfad(verzeichnis, timestamp);
        Path teilPfad = backupPfade.teilPfad();

        int included = 0;
        int skipped = 0;

        try {
            try (OutputStream fileOut = Files.newOutputStream(teilPfad);
                 ZipOutputStream zip = new ZipOutputStream(fileOut)) {
                for (MedienAsset asset : assets) {
                    try {
                        Resource resource = storageService.ladeAlsResource(asset.getStoragePfad());
                        ZipEntry entry = new ZipEntry(asset.getStoragePfad());
                        if (asset.getContentType() != null) {
                            entry.setComment(asset.getContentType());
                        }
                        zip.putNextEntry(entry);
                        try (InputStream in = oeffneMediendatei(resource)) {
                            byte[] puffer = new byte[8192];
                            int gelesen;
                            while ((gelesen = leseMediendatei(in, puffer)) != -1) {
                                zip.write(puffer, 0, gelesen);
                            }
                        }
                        zip.closeEntry();
                        included++;
                    } catch (StorageObjectNotFoundException e) {
                        log.warn("Datei-Backup-Skip — Asset {} fehlt im Storage", asset.getId());
                        skipped++;
                    }
                }
            }
        } catch (IOException | RuntimeException | Error e) {
            try {
                Files.deleteIfExists(teilPfad);
            } catch (IOException aufraeumFehler) {
                e.addSuppressed(aufraeumFehler);
            }
            throw e;
        }

        if (included == 0 && skipped > 0) {
            Files.deleteIfExists(teilPfad);
            log.warn("Datei-Backup nicht erstellt: alle {} Einträge wurden übersprungen", skipped);
            auditService.protokolliere(AuditAktion.DATEI_BACKUP_FEHLGESCHLAGEN,
                    "SYSTEM", null, "DATEI_BACKUP", "0 enthalten, " + skipped + " übersprungen");
            return new DateiBackupErgebnis(Optional.empty(), included, skipped);
        }

        Path zipPfad;
        try {
            zipPfad = veroeffentlicheBackup(teilPfad, backupPfade);
        } catch (IOException | RuntimeException | Error e) {
            try {
                Files.deleteIfExists(teilPfad);
            } catch (IOException aufraeumFehler) {
                e.addSuppressed(aufraeumFehler);
            }
            throw e;
        }

        String detail = zipPfad + " (" + included + " inkl., " + skipped + " skipped)";
        auditService.protokolliere(AuditAktion.DATEI_BACKUP_ERSTELLT, "SYSTEM", null, "DATEI_BACKUP", detail);
        log.info("Datei-Backup erstellt: {} (enthalten: {}, übersprungen: {})", zipPfad, included, skipped);
        return new DateiBackupErgebnis(Optional.of(zipPfad), included, skipped);
    }

    public record DateiBackupErgebnis(Optional<Path> pfad, int enthalten, int uebersprungen) {
    }

    private DateiBackupPfade reserviereBackupPfad(Path verzeichnis, String timestamp) throws IOException {
        int laufnummer = 0;
        while (true) {
            String suffix = laufnummer == 0 ? "" : "_" + laufnummer;
            Path zipPfad = verzeichnis.resolve(DATEI_PRAEFIX + timestamp + suffix + SUFFIX);
            Path teilPfad = verzeichnis.resolve(DATEI_PRAEFIX + timestamp + suffix + TEIL_SUFFIX);
            if (Files.exists(zipPfad)) {
                laufnummer++;
                continue;
            }
            try {
                Files.createFile(teilPfad);
                return new DateiBackupPfade(zipPfad, teilPfad);
            } catch (FileAlreadyExistsException e) {
                laufnummer++;
            }
        }
    }

    private int leseMediendatei(InputStream in, byte[] puffer) {
        try {
            return in.read(puffer);
        } catch (IOException e) {
            throw new StorageOperationException("Mediendatei konnte nicht gelesen werden", e);
        }
    }

    private InputStream oeffneMediendatei(Resource resource) {
        try {
            return resource.getInputStream();
        } catch (IOException e) {
            throw new StorageOperationException("Mediendatei konnte nicht gelesen werden", e);
        }
    }

    private record DateiBackupPfade(Path zipPfad, Path teilPfad) {
    }

    private Path veroeffentlicheBackup(Path teilPfad, DateiBackupPfade backupPfade) throws IOException {
        Path zipPfad = backupPfade.zipPfad();
        if (Files.exists(zipPfad)) {
            throw new FileAlreadyExistsException(zipPfad.toString());
        }
        Files.move(teilPfad, zipPfad);
        return zipPfad;
    }

    String zeitstempelFuerBackup() {
        return LocalDateTime.now().format(TIMESTAMP_FORMAT);
    }

    private void bereinigeUnfertigeBackups(Path verzeichnis) {
        Instant aelterAls = Instant.now().minus(UNFERTIGES_BACKUP_MAX_ALTER);
        try (Stream<Path> dateien = Files.list(verzeichnis)) {
            for (Path datei : dateien
                    .filter(pfad -> pfad.getFileName().toString().startsWith(DATEI_PRAEFIX)
                            && pfad.getFileName().toString().endsWith(TEIL_SUFFIX))
                    .toList()) {
                try {
                    entferneAlteTeildatei(datei, aelterAls);
                } catch (NoSuchFileException ignored) {
                    // Eine parallel abgeschlossene Sicherung hat die Teildatei bereits umbenannt.
                } catch (IOException e) {
                    log.warn("Unfertiges Datei-Backup konnte nicht entfernt werden: {}",
                            e.getClass().getSimpleName());
                }
            }
        } catch (NoSuchFileException ignored) {
            // Das Verzeichnis wurde parallel entfernt.
        } catch (IOException e) {
            log.warn("Unfertige Datei-Backups konnten nicht geprüft werden: {}",
                    e.getClass().getSimpleName());
        }
    }

    void entferneAlteTeildatei(Path datei, Instant aelterAls) throws IOException {
        if (Files.isRegularFile(datei)
                && Files.getLastModifiedTime(datei).toInstant().isBefore(aelterAls)) {
            Files.deleteIfExists(datei);
        }
    }

    /**
     * Listet vorhandene ZIP-Backups, neueste zuerst.
     */
    public List<Path> listeDateiBackups() throws IOException {
        Path verzeichnis = Paths.get(backupVerzeichnis);
        if (!Files.exists(verzeichnis)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.list(verzeichnis)) {
            List<Path> liste = new ArrayList<>();
            stream.filter(p -> p.getFileName().toString().startsWith(DATEI_PRAEFIX)
                            && p.getFileName().toString().endsWith(SUFFIX))
                    .sorted(Comparator.reverseOrder())
                    .forEach(liste::add);
            return liste;
        }
    }

    /**
     * Liest den Inhalt einer Backup-Datei für den HTTP-Download.
     */
    public byte[] leseDateiBackup(String dateiname) throws IOException {
        validiereDateiname(dateiname);
        Path pfad = Paths.get(backupVerzeichnis).resolve(dateiname);
        return Files.readAllBytes(pfad);
    }

    /**
     * Löscht eine Backup-Datei.
     */
    public void loescheDateiBackup(String dateiname) throws IOException {
        validiereDateiname(dateiname);
        Path pfad = Paths.get(backupVerzeichnis).resolve(dateiname);
        Files.deleteIfExists(pfad);
    }

    private void validiereDateiname(String dateiname) {
        if (dateiname == null || dateiname.isBlank()) {
            throw new IllegalArgumentException("Dateiname darf nicht leer sein");
        }
        if (dateiname.contains("..") || dateiname.contains("/") || dateiname.contains("\\")) {
            throw new IllegalArgumentException("Ungültiger Dateiname: " + dateiname);
        }
        if (!dateiname.startsWith(DATEI_PRAEFIX) || !dateiname.endsWith(SUFFIX)) {
            throw new IllegalArgumentException(
                    "Erwartet '" + DATEI_PRAEFIX + "<ts>" + SUFFIX + "', war: " + dateiname);
        }
    }
}
