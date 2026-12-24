package ch.sponsorplatz.organisation;

import java.time.LocalDate;
import java.util.UUID;

public record EngagementLoeschVorschau(
        UUID id,
        String status,
        LocalDate laufzeitVon,
        LocalDate laufzeitBis) {
}
