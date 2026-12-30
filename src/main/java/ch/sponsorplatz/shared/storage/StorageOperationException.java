package ch.sponsorplatz.shared.storage;

import java.nio.file.FileSystemException;
import java.util.Set;

/**
 * Speicherfehler ohne Dateipfad in Meldung oder Ursachen-Kette.
 */
public class StorageOperationException extends RuntimeException {

    private static final Set<String> ERLAUBTE_DATEISYSTEMGRUENDE = Set.of(
            "File name too long",
            "Input/output error",
            "No space left on device",
            "Operation not permitted",
            "Permission denied",
            "Read-only file system",
            "Too many levels of symbolic links or unable to access attributes of symbolic link",
            "Not a directory",
            "Is a directory");

    private final Class<? extends Throwable> ursacheKlasse;

    public StorageOperationException(String meldung, Throwable ursache) {
        super(meldung + " (" + beschreibung(ursache) + ")");
        this.ursacheKlasse = ursache.getClass();
    }

    public Class<? extends Throwable> ursacheKlasse() {
        return ursacheKlasse;
    }

    private static String beschreibung(Throwable ursache) {
        String klasse = ursache.getClass().getSimpleName();
        String grund = ursache instanceof FileSystemException dateifehler
                ? dateifehler.getReason()
                : ursache.getMessage();
        if (grund == null || !ERLAUBTE_DATEISYSTEMGRUENDE.contains(grund)) {
            return klasse;
        }
        return klasse + ": " + grund;
    }
}
