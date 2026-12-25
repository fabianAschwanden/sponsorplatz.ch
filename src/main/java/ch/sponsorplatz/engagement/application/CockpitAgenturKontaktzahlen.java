package ch.sponsorplatz.engagement.application;

import java.util.UUID;

public record CockpitAgenturKontaktzahlen(UUID agenturId, long kontakte, long beratungen, long kunden) {
}
