package ch.sponsorplatz.engagement.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class EngagementAbfragen {

    private final EngagementAblage ablage;

    public EngagementAbfragen(EngagementAblage ablage) {
        this.ablage = ablage;
    }

    public List<EngagementAnsicht> findeVeroeffentlichte() {
        return ablage.findeVeroeffentlichte();
    }

    public List<EngagementAnsicht> findeVeroeffentlichteNachSponsor(UUID sponsorId) {
        return ablage.findeVeroeffentlichteNachSponsor(sponsorId);
    }

    public List<EngagementAnsicht> findeNachOrganisation(UUID organisationId) {
        return ablage.findeNachOrganisation(organisationId);
    }

    public Optional<EngagementAnsicht> findeNachId(UUID engagementId) {
        return ablage.findeNachId(engagementId);
    }

    public Map<UUID, UUID> findeIdsNachAnfragen(Collection<UUID> anfrageIds) {
        return ablage.findeIdsNachAnfragen(anfrageIds);
    }
}
