package ch.sponsorplatz.engagement.application;

import java.math.BigDecimal;

public record CockpitSumme(BigDecimal betragChf, long kontakte, long beratungen, long kunden) {
}
