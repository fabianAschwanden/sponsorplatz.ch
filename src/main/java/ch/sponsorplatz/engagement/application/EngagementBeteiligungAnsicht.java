package ch.sponsorplatz.engagement.application;

import ch.sponsorplatz.engagement.domain.EngagementBeteiligungStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record EngagementBeteiligungAnsicht(
        UUID id,
        UUID sponsorId,
        String sponsorName,
        String sponsorSlug,
        EngagementBeteiligungStatus status,
        BigDecimal betragChf,
        Instant eingeladenAm,
        Instant entschiedenAm,
        List<EngagementGegenleistungAnsicht> gegenleistungen) {

    public EngagementBeteiligungAnsicht {
        gegenleistungen = List.copyOf(gegenleistungen);
    }

    public EngagementBeteiligungAnsicht ohneBetrag() {
        return new EngagementBeteiligungAnsicht(
                id, sponsorId, sponsorName, sponsorSlug, status, null,
                eingeladenAm, entschiedenAm, gegenleistungen);
    }
}
