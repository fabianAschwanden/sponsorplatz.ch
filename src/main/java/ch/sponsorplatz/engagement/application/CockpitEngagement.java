package ch.sponsorplatz.engagement.application;

import java.math.BigDecimal;
import java.util.UUID;

public record CockpitEngagement(UUID id, String vereinName, String paketName, BigDecimal betragChf) {
}
