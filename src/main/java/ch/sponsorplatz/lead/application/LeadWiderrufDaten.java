package ch.sponsorplatz.lead.application;

import java.util.UUID;

public record LeadWiderrufDaten(UUID leadId, UUID einwilligungId) {
}
