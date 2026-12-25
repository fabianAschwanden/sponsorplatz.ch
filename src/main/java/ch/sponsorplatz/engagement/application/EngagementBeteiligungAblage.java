package ch.sponsorplatz.engagement.application;

import ch.sponsorplatz.engagement.domain.EngagementBeteiligung;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EngagementBeteiligungAblage {

    EngagementBeteiligung speichere(EngagementBeteiligung beteiligung);

    void aktualisiere(EngagementBeteiligung beteiligung);

    Optional<EngagementBeteiligung> findeNachId(UUID beteiligungId);

    Optional<EngagementBeteiligung> findeNachEngagementUndSponsor(UUID engagementId, UUID sponsorId);

    List<EngagementBeteiligungAnsicht> findeAnsichtenNachEngagement(UUID engagementId);

    boolean istSponsorBeteiligt(UUID engagementId, UUID sponsorId);
}
