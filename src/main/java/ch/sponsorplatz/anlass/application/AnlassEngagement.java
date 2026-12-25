package ch.sponsorplatz.anlass.application;

import java.util.UUID;

public record AnlassEngagement(UUID id, UUID sponsorId, String sponsorName) {
}
