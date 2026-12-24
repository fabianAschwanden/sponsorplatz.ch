package ch.sponsorplatz.vorteilsseite.application;

public class VorteilsseiteZugriffVerweigertException extends RuntimeException {

    public VorteilsseiteZugriffVerweigertException() {
        super("Für diese Vorteilsseite fehlt das Bearbeitungsrecht.");
    }
}
