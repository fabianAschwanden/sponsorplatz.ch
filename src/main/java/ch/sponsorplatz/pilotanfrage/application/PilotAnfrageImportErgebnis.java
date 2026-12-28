package ch.sponsorplatz.pilotanfrage.application;

public record PilotAnfrageImportErgebnis(
        int uebernommen,
        int bereitsVorhanden,
        int fehlerAusgelassen,
        int quellstatusGeaendert) {
}
