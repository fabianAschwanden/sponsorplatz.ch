package ch.sponsorplatz.engagement.adapter.out.persistenz;

import ch.sponsorplatz.engagement.application.EngagementBeteiligungAblage;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungAnsicht;
import ch.sponsorplatz.engagement.domain.EngagementBeteiligung;
import ch.sponsorplatz.organisation.Organisation;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class EngagementBeteiligungJpaAdapter implements EngagementBeteiligungAblage {

    private final EngagementBeteiligungRepository repository;
    private final EntityManager entityManager;

    public EngagementBeteiligungJpaAdapter(
            EngagementBeteiligungRepository repository, EntityManager entityManager) {
        this.repository = repository;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public EngagementBeteiligung speichere(EngagementBeteiligung beteiligung) {
        return repository.save(erstelleEntity(beteiligung)).zuDomain();
    }

    @Override
    @Transactional
    public void aktualisiere(EngagementBeteiligung beteiligung) {
        EngagementBeteiligungEntity entity = repository.findById(beteiligung.id())
                .orElseThrow(() -> new IllegalStateException("Die Beteiligung wurde nicht gefunden."));
        entity.setzeWerte(beteiligung);
        repository.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<EngagementBeteiligung> findeNachId(UUID beteiligungId) {
        return repository.findById(beteiligungId).map(EngagementBeteiligungEntity::zuDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<EngagementBeteiligung> findeNachEngagementUndSponsor(UUID engagementId, UUID sponsorId) {
        return repository.findeNachEngagementUndSponsor(engagementId, sponsorId)
                .map(EngagementBeteiligungEntity::zuDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EngagementBeteiligungAnsicht> findeAnsichtenNachEngagement(UUID engagementId) {
        return repository.findeAnsichtenNachEngagement(engagementId).stream()
                .map(EngagementBeteiligungEntity::zuAnsicht)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean istSponsorBeteiligt(UUID engagementId, UUID sponsorId) {
        return repository.existsByEngagement_IdAndSponsor_Id(engagementId, sponsorId);
    }

    private EngagementBeteiligungEntity erstelleEntity(EngagementBeteiligung beteiligung) {
        return new EngagementBeteiligungEntity(
                beteiligung,
                entityManager.getReference(EngagementEntity.class, beteiligung.engagementId()),
                entityManager.getReference(Organisation.class, beteiligung.sponsorId()));
    }
}
