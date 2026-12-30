package ch.sponsorplatz.shared.storage.lokal;

import ch.sponsorplatz.shared.storage.StorageObjectNotFoundException;
import ch.sponsorplatz.shared.storage.StorageOperationException;
import ch.sponsorplatz.shared.storage.StorageService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

/**
 * Lokale Datei-Speicherung — Default-Implementierung für dev/test/prod-onprem.
 * Speichert unter dem konfigurierten Basis-Pfad (default: ./uploads/).
 *
 * <p>Aktiv, wenn {@code sponsorplatz.storage.provider} fehlt oder {@code lokal} ist.
 */
@Service
@ConditionalOnProperty(name = "sponsorplatz.storage.provider", havingValue = "lokal", matchIfMissing = true)
public class LokalerStorageService implements StorageService {

    private final Path basisPfad;

    public LokalerStorageService(
            @Value("${sponsorplatz.storage.lokal.basis-pfad:./uploads}") String basisPfad) {
        this.basisPfad = Paths.get(basisPfad).toAbsolutePath().normalize();
        erstelleVerzeichnis(this.basisPfad);
    }

    @Override
    public String speichere(MultipartFile datei, String zielpfad) {
        Path ziel = zielpfad(zielpfad);
        try {
            erstelleVerzeichnis(ziel.getParent());
            pruefeRealeLage(ziel);
            Files.copy(datei.getInputStream(), ziel, StandardCopyOption.REPLACE_EXISTING);
            return zielpfad;
        } catch (IOException e) {
            throw new StorageOperationException("Datei konnte nicht gespeichert werden", e);
        }
    }

    @Override
    public String speichereBytes(byte[] inhalt, String contentType, String zielpfad) {
        Path ziel = zielpfad(zielpfad);
        try {
            erstelleVerzeichnis(ziel.getParent());
            pruefeRealeLage(ziel);
            Files.write(ziel, inhalt);
            return zielpfad;
        } catch (IOException e) {
            throw new StorageOperationException("Datei-Bytes konnten nicht gespeichert werden", e);
        }
    }

    @Override
    public void loesche(String storagePfad) {
        Path pfad = zielpfad(storagePfad);
        try {
            Files.deleteIfExists(pfad);
        } catch (IOException e) {
            throw new StorageOperationException("Datei konnte nicht gelöscht werden", e);
        }
    }

    @Override
    public Resource ladeAlsResource(String storagePfad) {
        Path pfad;
        try {
            pfad = zielpfad(storagePfad);
        } catch (IllegalArgumentException e) {
            throw new StorageObjectNotFoundException();
        } catch (StorageOperationException e) {
            if (e.ursacheKlasse() == NoSuchFileException.class) {
                throw new StorageObjectNotFoundException();
            }
            throw e;
        }
        try {
            Resource resource = new UrlResource(pfad.toUri());
            if (resource.exists() && resource.isReadable()) {
                return resource;
            }
            throw new StorageObjectNotFoundException();
        } catch (MalformedURLException e) {
            throw new StorageOperationException("Ungültiger Storage-Pfad", e);
        }
    }

    private Path zielpfad(String storagePfad) {
        if (storagePfad == null || storagePfad.isBlank()) {
            throw new IllegalArgumentException("Storage-Pfad darf nicht leer sein");
        }
        try {
            Path relativ = Paths.get(storagePfad);
            if (relativ.isAbsolute()) {
                throw new IllegalArgumentException("Absoluter Storage-Pfad ist nicht erlaubt");
            }
            for (Path teil : relativ) {
                if ("..".equals(teil.toString())) {
                    throw new IllegalArgumentException("Storage-Pfad darf nicht nach oben führen");
                }
            }
            Path ziel = basisPfad.resolve(relativ).normalize();
            if (ziel.equals(basisPfad) || !ziel.startsWith(basisPfad)) {
                throw new IllegalArgumentException("Storage-Ziel liegt ausserhalb der Ablage");
            }
            pruefeRealeLage(ziel);
            return ziel;
        } catch (InvalidPathException e) {
            throw new IllegalArgumentException("Ungültiger Storage-Pfad");
        }
    }

    private void pruefeRealeLage(Path ziel) {
        try {
            Path vorhanden = ziel;
            while (vorhanden != null && !Files.exists(vorhanden, LinkOption.NOFOLLOW_LINKS)) {
                vorhanden = vorhanden.getParent();
            }
            Path realeBasis = basisPfad.toRealPath();
            Path realerVorfahr = vorhanden == null ? realeBasis : vorhanden.toRealPath();
            if (!realerVorfahr.startsWith(realeBasis)) {
                throw new IllegalArgumentException("Storage-Ziel liegt ausserhalb der Ablage");
            }
        } catch (IOException e) {
            throw new StorageOperationException("Storage-Ziel kann nicht geprüft werden", e);
        }
    }

    private void erstelleVerzeichnis(Path pfad) {
        try {
            Files.createDirectories(pfad);
        } catch (IOException e) {
            throw new StorageOperationException("Verzeichnis konnte nicht erstellt werden", e);
        }
    }
}

