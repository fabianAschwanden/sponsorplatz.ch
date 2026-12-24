package ch.sponsorplatz.pilotanfrage.application;

public record PilotEinladungEinstellungen(int tageslimit) {
    public PilotEinladungEinstellungen {
        if (tageslimit < 1) {
            throw new IllegalArgumentException("Das Tageslimit muss mindestens eine Einladung erlauben.");
        }
    }
}
