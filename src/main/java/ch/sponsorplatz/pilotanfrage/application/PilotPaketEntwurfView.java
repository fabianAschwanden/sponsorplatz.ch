package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotPaketEntwurfStatus;

import java.util.UUID;

public record PilotPaketEntwurfView(
        UUID id,
        UUID organisationId,
        String paketname,
        String gegenleistungen,
        PilotPaketEntwurfStatus status) {
}
