package ch.sponsorplatz.engagement.application;

import ch.sponsorplatz.engagement.domain.Engagement;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface EngagementAblage {

    Optional<UUID> findeIdNachAnfrage(UUID anfrageId);

    Engagement speichere(Engagement engagement);

    Optional<Engagement> findeDomainNachId(UUID engagementId);

    void aktualisiere(Engagement engagement);

    List<EngagementAnsicht> findeVeroeffentlichte();

    List<EngagementAnsicht> findeVeroeffentlichteNachSponsor(UUID sponsorId);

    List<EngagementAnsicht> findeNachOrganisation(UUID organisationId);

    Optional<EngagementAnsicht> findeNachId(UUID engagementId);

    Map<UUID, UUID> findeIdsNachAnfragen(Collection<UUID> anfrageIds);
}
