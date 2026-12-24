package ch.sponsorplatz.pilotanfrage.application;

public record PilotAnfrageSpeicherErgebnis(
        boolean gespeichert, boolean markeVorgemerkt, boolean einladungUngueltig) {

    public PilotAnfrageSpeicherErgebnis(boolean gespeichert, boolean markeVorgemerkt) {
        this(gespeichert, markeVorgemerkt, false);
    }
}
