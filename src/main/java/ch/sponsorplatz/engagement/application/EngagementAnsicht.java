package ch.sponsorplatz.engagement.application;

import ch.sponsorplatz.engagement.domain.EngagementStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record EngagementAnsicht(
        UUID id,
        UUID anfrageId,
        UUID vereinId,
        String vereinName,
        String vereinSlug,
        String vereinBranche,
        String vereinPostleitzahl,
        String vereinOrt,
        boolean vereinBeispiel,
        UUID sponsorId,
        String sponsorName,
        String sponsorSlug,
        boolean sponsorBeispiel,
        UUID paketId,
        String paketName,
        UUID projektId,
        String projektName,
        String projektSlug,
        String projektOrt,
        LocalDate laufzeitVon,
        LocalDate laufzeitBis,
        BigDecimal betragChf,
        EngagementStatus status,
        boolean veroeffentlicht,
        Instant erstelltAm,
        List<EngagementGegenleistungAnsicht> gegenleistungen) {

    public EngagementAnsicht {
        gegenleistungen = List.copyOf(gegenleistungen);
    }
}
