package ch.sponsorplatz.benutzer.application;

public class KontoLoeschungBestaetigungException extends IllegalArgumentException {

    public KontoLoeschungBestaetigungException() {
        super("Die Bestätigung stimmt nicht.");
    }
}
