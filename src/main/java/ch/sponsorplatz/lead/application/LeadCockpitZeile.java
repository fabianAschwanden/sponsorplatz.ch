package ch.sponsorplatz.lead.application;

import java.util.UUID;

public record LeadCockpitZeile(UUID engagementId, long kontakte, long beratungen, long kunden) {
}
