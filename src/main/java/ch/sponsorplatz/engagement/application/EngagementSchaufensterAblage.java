package ch.sponsorplatz.engagement.application;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EngagementSchaufensterAblage {
    List<EngagementSchaufensterDatensatz> findeFreigegebeneEngagements();

    Optional<EngagementSchaufensterPflegeAnsicht> findePflegeAnsicht(UUID engagementId);

    boolean speichere(
            UUID engagementId,
            boolean freigegeben,
            String bringtVerein,
            String bringtSponsor,
            String bringtMitglieder);
}
