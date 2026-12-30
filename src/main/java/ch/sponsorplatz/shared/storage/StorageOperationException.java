package ch.sponsorplatz.shared.storage;

/**
 * Speicherfehler ohne Dateipfad in Meldung oder Ursachen-Kette.
 */
public class StorageOperationException extends RuntimeException {

    private final Class<? extends Throwable> ursacheKlasse;

    public StorageOperationException(String meldung, Throwable ursache) {
        super(meldung + " (" + ursache.getClass().getSimpleName() + ")");
        this.ursacheKlasse = ursache.getClass();
    }

    public Class<? extends Throwable> ursacheKlasse() {
        return ursacheKlasse;
    }
}
