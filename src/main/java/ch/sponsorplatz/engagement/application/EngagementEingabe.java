package ch.sponsorplatz.engagement.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record EngagementEingabe(
        UUID anfrageId,
        UUID vereinId,
        UUID sponsorId,
        UUID paketId,
        LocalDate laufzeitVon,
        LocalDate laufzeitBis,
        BigDecimal betragChf) {
}
