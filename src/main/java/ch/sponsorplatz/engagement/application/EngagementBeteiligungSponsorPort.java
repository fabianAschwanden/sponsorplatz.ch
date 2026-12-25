package ch.sponsorplatz.engagement.application;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EngagementBeteiligungSponsorPort {

    List<EngagementBeteiligungSponsor> findeGepruefteSponsoren();

    Optional<EngagementBeteiligungSponsor> findeGeprueftenSponsor(UUID sponsorId);
}
