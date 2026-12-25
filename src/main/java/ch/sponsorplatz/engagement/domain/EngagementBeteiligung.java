package ch.sponsorplatz.engagement.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record EngagementBeteiligung(
        UUID id,
        UUID engagementId,
        UUID sponsorId,
        EngagementBeteiligungStatus status,
        BigDecimal betragChf,
        Instant eingeladenAm,
        Instant entschiedenAm,
        List<EngagementGegenleistung> gegenleistungen) {

    public EngagementBeteiligung {
        Objects.requireNonNull(id, "Eine Beteiligungs-ID ist erforderlich.");
        Objects.requireNonNull(engagementId, "Ein Engagement ist erforderlich.");
        Objects.requireNonNull(sponsorId, "Ein Sponsor ist erforderlich.");
        Objects.requireNonNull(status, "Ein Beteiligungsstatus ist erforderlich.");
        Objects.requireNonNull(eingeladenAm, "Der Einladungszeitpunkt ist erforderlich.");
        if (betragChf != null && betragChf.signum() < 0) {
            throw new IllegalArgumentException("Der Betrag darf nicht negativ sein.");
        }
        if ((status == EngagementBeteiligungStatus.ANGEFRAGT) != (entschiedenAm == null)) {
            throw new IllegalArgumentException("Der Entscheidungszeitpunkt passt nicht zum Status.");
        }
        gegenleistungen = List.copyOf(Objects.requireNonNull(gegenleistungen));
    }

    public EngagementBeteiligung zusagen(Instant zeitpunkt) {
        return entscheide(EngagementBeteiligungStatus.ZUGESAGT, zeitpunkt);
    }

    public EngagementBeteiligung ablehnen(Instant zeitpunkt) {
        return entscheide(EngagementBeteiligungStatus.ABGELEHNT, zeitpunkt);
    }

    private EngagementBeteiligung entscheide(EngagementBeteiligungStatus entscheid, Instant zeitpunkt) {
        if (status != EngagementBeteiligungStatus.ANGEFRAGT) {
            throw new IllegalStateException("Diese Einladung wurde bereits beantwortet.");
        }
        return new EngagementBeteiligung(
                id, engagementId, sponsorId, entscheid, betragChf, eingeladenAm,
                Objects.requireNonNull(zeitpunkt), gegenleistungen);
    }
}
