package ch.sponsorplatz.pilotanfrage.adapter.in.web;

import java.util.List;

public record PilotAnfrageImportVorschauAnsicht(
        String id,
        int neu,
        int bereitsVorhanden,
        int quellstatusAbweichend,
        int fehler,
        List<PilotAnfrageImportFehlerAnsicht> fehlerzeilen) {
}
