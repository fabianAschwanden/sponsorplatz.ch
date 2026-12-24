package ch.sponsorplatz.pilotanfrage.application;

public class PilotPaketEntwurfZugriffVerweigertException extends RuntimeException {

    public PilotPaketEntwurfZugriffVerweigertException() {
        super("Für diese Aktion fehlt die Bearbeitungsberechtigung der Organisation.");
    }
}
