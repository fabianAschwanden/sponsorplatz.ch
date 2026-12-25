package ch.sponsorplatz.engagement.application;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record EngagementBeteiligungEingabe(
        UUID sponsorId,
        BigDecimal betragChf,
        List<EngagementBeteiligungGegenleistungEingabe> gegenleistungen) {

    public EngagementBeteiligungEingabe {
        gegenleistungen = gegenleistungen == null ? List.of() : List.copyOf(gegenleistungen);
    }
}
