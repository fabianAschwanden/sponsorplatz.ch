package ch.sponsorplatz.shared.storage;

/**
 * Wird von {@link StorageService#ladeAlsResource(String)} geworfen, wenn das
 * referenzierte Objekt im Storage-Backend nicht (mehr) existiert.
 *
 * <p>Provider-agnostisch und ohne Speicherpfad, damit Fehlermeldungen keine
 * internen Ablageorte offenlegen. Aufrufer können semantisch reagieren
 * (z.B. {@link ch.sponsorplatz.projekt.MedienController#ausliefern} liefert
 * HTTP 404 statt 500 bei verwaisten Medien-Assets).
 */
public class StorageObjectNotFoundException extends RuntimeException {

    public StorageObjectNotFoundException() {
        super("Datei nicht gefunden");
    }

    public StorageObjectNotFoundException(String ignoredStoragePfad) {
        this();
    }

    public StorageObjectNotFoundException(String ignoredStoragePfad, Throwable ignoredUrsache) {
        this();
    }
}
