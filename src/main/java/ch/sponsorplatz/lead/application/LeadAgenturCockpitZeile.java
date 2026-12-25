package ch.sponsorplatz.lead.application;

import java.util.UUID;

public record LeadAgenturCockpitZeile(UUID agenturId, long kontakte, long beratungen, long kunden) {
}
