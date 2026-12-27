package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.Einwilligung;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;

public record PilotAnfrageImportDatensatz(
        String quellId,
        PilotAnfrage anfrage,
        Einwilligung einwilligung,
        boolean quellstatusAbweichend) {
}
