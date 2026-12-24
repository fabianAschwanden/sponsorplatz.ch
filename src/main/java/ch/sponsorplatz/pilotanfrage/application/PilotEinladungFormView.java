package ch.sponsorplatz.pilotanfrage.application;

public record PilotEinladungFormView(
        boolean gueltig,
        String token,
        String vereinsName,
        String email,
        String sponsorName,
        String nachricht) {

    public static PilotEinladungFormView ungueltig() {
        return new PilotEinladungFormView(false, null, null, null, null, null);
    }
}
