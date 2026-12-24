package ch.sponsorplatz.sponsorart.application;

public class SponsorArtZugriffVerweigertException extends RuntimeException {

    public SponsorArtZugriffVerweigertException() {
        super("Für diese Sponsor-Daten fehlt die Berechtigung.");
    }
}
