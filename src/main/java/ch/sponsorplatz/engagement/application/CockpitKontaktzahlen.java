package ch.sponsorplatz.engagement.application;

import java.util.UUID;

public record CockpitKontaktzahlen(UUID engagementId, long kontakte, long beratungen, long kunden) {
}
