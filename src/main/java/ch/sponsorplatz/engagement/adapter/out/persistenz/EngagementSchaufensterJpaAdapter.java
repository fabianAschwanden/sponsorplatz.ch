package ch.sponsorplatz.engagement.adapter.out.persistenz;

import ch.sponsorplatz.engagement.application.EngagementSchaufensterAblage;
import ch.sponsorplatz.engagement.application.EngagementSchaufensterDatensatz;
import ch.sponsorplatz.engagement.application.EngagementSchaufensterPflegeAnsicht;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class EngagementSchaufensterJpaAdapter implements EngagementSchaufensterAblage {

    private final EngagementRepository engagements;

    public EngagementSchaufensterJpaAdapter(EngagementRepository engagements) {
        this.engagements = engagements;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EngagementSchaufensterDatensatz> findeFreigegebeneEngagements() {
        return engagements.findeFreigegebeneFuerSchaufenster().stream()
                .map(EngagementEntity::zuSchaufensterDatensatz)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<EngagementSchaufensterPflegeAnsicht> findePflegeAnsicht(UUID engagementId) {
        return engagements.findeNachId(engagementId)
                .map(EngagementEntity::zuSchaufensterPflegeAnsicht);
    }

    @Override
    @Transactional
    public boolean speichere(
            UUID engagementId,
            boolean freigegeben,
            String bringtVerein,
            String bringtSponsor,
            String bringtMitglieder) {
        return engagements.findeNachId(engagementId)
                .map(engagement -> {
                    engagement.setzeSchaufenster(
                            freigegeben, bringtVerein, bringtSponsor, bringtMitglieder);
                    return true;
                })
                .orElse(false);
    }
}
