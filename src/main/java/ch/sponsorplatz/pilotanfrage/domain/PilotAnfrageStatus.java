package ch.sponsorplatz.pilotanfrage.domain;

public enum PilotAnfrageStatus {
    NEU,
    VORGEMERKT,
    ZUGESAGT,
    ABGELEHNT;

    public PilotAnfrageStatus vormerken() {
        if (this != NEU && this != VORGEMERKT) {
            throw new IllegalStateException("Nur offene Pilot-Anfragen können vorgemerkt werden.");
        }
        return VORGEMERKT;
    }

    public PilotAnfrageStatus zusagen() {
        if (this != NEU && this != VORGEMERKT) {
            throw new IllegalStateException("Nur offene Pilot-Anfragen können zugesagt werden.");
        }
        return ZUGESAGT;
    }

    public PilotAnfrageStatus ablehnen(String grund) {
        if (grund == null || grund.isBlank()) {
            throw new IllegalArgumentException("Für eine Absage braucht es einen Grund.");
        }
        if (this != NEU && this != VORGEMERKT) {
            throw new IllegalStateException("Nur offene Pilot-Anfragen können abgelehnt werden.");
        }
        return ABGELEHNT;
    }
}
