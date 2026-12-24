package ch.sponsorplatz.pilotanfrage.application;

import java.util.UUID;

public record PilotAnfrageEinladungBezug(
        UUID einladungId,
        UUID sponsorOrganisationId,
        String sponsorName) {
}
