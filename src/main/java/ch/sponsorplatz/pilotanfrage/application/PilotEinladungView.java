package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotEinladungStatus;

import java.time.Instant;
import java.util.UUID;

public record PilotEinladungView(
        UUID id,
        String vereinsName,
        String nachricht,
        Instant erstelltAm,
        Instant gueltigBis,
        PilotEinladungStatus status) {
}
