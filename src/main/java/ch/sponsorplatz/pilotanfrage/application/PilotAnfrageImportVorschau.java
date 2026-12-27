package ch.sponsorplatz.pilotanfrage.application;

import java.util.List;
import java.util.UUID;

public record PilotAnfrageImportVorschau(
        UUID id,
        int neu,
        int bereitsVorhanden,
        int quellstatusAbweichend,
        int ohnePlz,
        List<PilotAnfrageImportFehler> fehlerzeilen) {

    public PilotAnfrageImportVorschau {
        fehlerzeilen = List.copyOf(fehlerzeilen);
    }

    public int fehler() {
        return fehlerzeilen.size();
    }
}
