package ch.sponsorplatz.vorteilsseite.application;

public class VorteilsseiteNichtGefundenException extends RuntimeException {

    public VorteilsseiteNichtGefundenException() {
        super("Die Vorteilsseite wurde nicht gefunden.");
    }
}
