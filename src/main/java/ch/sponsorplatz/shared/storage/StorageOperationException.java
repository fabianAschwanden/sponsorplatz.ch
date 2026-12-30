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
            "Too many levels of symbolic links");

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
        if (!(ursache instanceof FileSystemException dateifehler)) {
            return klasse;
        }
        String grund = dateifehler.getReason();
        if (grund == null || !ERLAUBTE_DATEISYSTEMGRUENDE.contains(grund)
                || enthaeltPfad(grund, dateifehler)) {
            return klasse;
        }
        return klasse + ": " + grund;
    }

    private static boolean enthaeltPfad(String grund, FileSystemException dateifehler) {
        return enthaeltPfadteil(grund, dateifehler.getFile())
                || enthaeltPfadteil(grund, dateifehler.getOtherFile());
    }

    private static boolean enthaeltPfadteil(String grund, String pfad) {
        if (pfad == null || pfad.isBlank()) {
            return false;
        }
        int trenner = Math.max(pfad.lastIndexOf('/'), pfad.lastIndexOf('\\'));
        String dateiname = pfad.substring(trenner + 1);
        return grund.contains(pfad) || !dateiname.isBlank() && grund.contains(dateiname);
    }
}
