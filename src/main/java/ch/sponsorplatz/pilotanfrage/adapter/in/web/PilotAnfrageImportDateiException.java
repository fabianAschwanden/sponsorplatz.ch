package ch.sponsorplatz.pilotanfrage.adapter.in.web;

public class PilotAnfrageImportDateiException extends RuntimeException {

    private final String meldungsschluessel;

    public PilotAnfrageImportDateiException(String meldungsschluessel) {
        this.meldungsschluessel = meldungsschluessel;
    }

    public String meldungsschluessel() {
        return meldungsschluessel;
    }
}
