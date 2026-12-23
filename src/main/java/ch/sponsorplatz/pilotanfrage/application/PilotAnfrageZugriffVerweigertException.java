package ch.sponsorplatz.pilotanfrage.application;

public class PilotAnfrageZugriffVerweigertException extends RuntimeException {

    public PilotAnfrageZugriffVerweigertException() {
        super("Für diese Aktion ist die Rolle Plattform-Admin erforderlich.");
    }
}
