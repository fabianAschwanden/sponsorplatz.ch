package ch.sponsorplatz.engagement.adapter.out.persistenz;

import ch.sponsorplatz.engagement.application.CockpitAblage;
import ch.sponsorplatz.engagement.application.CockpitEngagement;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class CockpitJpaAdapter implements CockpitAblage {

    private final EngagementRepository engagements;

    public CockpitJpaAdapter(EngagementRepository engagements) {
        this.engagements = engagements;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CockpitEngagement> findeEngagements(UUID sponsorId) {
        return engagements.findeCockpitEngagements(sponsorId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BigDecimal> summiereBetrag(UUID sponsorId) {
        List<BigDecimal> summen = engagements.summiereCockpitBetrag(sponsorId);
        return summen.isEmpty() ? Optional.empty() : Optional.ofNullable(summen.get(0));
    }
}
