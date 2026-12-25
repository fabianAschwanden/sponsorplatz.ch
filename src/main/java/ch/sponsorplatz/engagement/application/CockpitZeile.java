package ch.sponsorplatz.engagement.application;

import java.math.BigDecimal;
import java.util.UUID;

public record CockpitZeile(
        UUID engagementId,
        String vereinName,
        String paketName,
        BigDecimal betragChf,
        long kontakte,
        long beratungen,
        long kunden,
        boolean ohneEngagement) {
}
