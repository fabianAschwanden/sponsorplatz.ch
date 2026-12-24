package ch.sponsorplatz.pilotanfrage.application;

import java.util.UUID;

public record PilotEinladungMailEvent(
        UUID einladungId,
        String empfaengerEmail,
        String vereinsName,
        String sponsorName,
        String token) {
}
