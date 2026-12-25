package ch.sponsorplatz.engagement.application;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CockpitAblage {

    List<CockpitEngagement> findeEngagements(UUID sponsorId);

    Optional<BigDecimal> summiereBetrag(UUID sponsorId);
}
