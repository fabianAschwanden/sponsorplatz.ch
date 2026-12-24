package ch.sponsorplatz.engagement.adapter.out.persistenz;

import ch.sponsorplatz.engagement.application.EngagementAblage;
import ch.sponsorplatz.engagement.application.EngagementAnsicht;
import ch.sponsorplatz.engagement.domain.Engagement;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.projekt.SponsoringPaket;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Repository
public class EngagementJpaAdapter implements EngagementAblage {

    private final EngagementRepository repository;
    private final EntityManager entityManager;

    public EngagementJpaAdapter(EngagementRepository repository, EntityManager entityManager) {
        this.repository = repository;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> findeIdNachAnfrage(UUID anfrageId) {
        return repository.findeIdNachAnfrage(anfrageId);
    }

    @Override
    @Transactional
    public Engagement speichere(Engagement engagement) {
        return repository.save(erstelleEntity(engagement)).zuDomain();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Engagement> findeDomainNachId(UUID engagementId) {
        return repository.findeNachId(engagementId).map(EngagementEntity::zuDomain);
    }

    @Override
    @Transactional
    public void aktualisiere(Engagement engagement) {
        EngagementEntity entity = erstelleEntity(engagement);
        repository.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EngagementAnsicht> findeVeroeffentlichte() {
        return repository.findeVeroeffentlichte().stream().map(EngagementEntity::zuAnsicht).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EngagementAnsicht> findeVeroeffentlichteNachSponsor(UUID sponsorId) {
        return repository.findeVeroeffentlichteNachSponsor(sponsorId).stream()
                .map(EngagementEntity::zuAnsicht).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EngagementAnsicht> findeNachOrganisation(UUID organisationId) {
        return repository.findeNachOrganisation(organisationId).stream()
                .map(EngagementEntity::zuAnsicht).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<EngagementAnsicht> findeNachId(UUID engagementId) {
        return repository.findeNachId(engagementId).map(EngagementEntity::zuAnsicht);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, UUID> findeIdsNachAnfragen(Collection<UUID> anfrageIds) {
        if (anfrageIds == null || anfrageIds.isEmpty()) {
            return Map.of();
        }
        return repository.findeIdPaareNachAnfragen(anfrageIds).stream()
                .collect(Collectors.toUnmodifiableMap(paar -> (UUID) paar[0], paar -> (UUID) paar[1]));
    }

    private EngagementEntity erstelleEntity(Engagement engagement) {
        return new EngagementEntity(
                engagement,
                entityManager.getReference(Organisation.class, engagement.vereinId()),
                entityManager.getReference(Organisation.class, engagement.sponsorId()),
                entityManager.getReference(SponsoringPaket.class, engagement.paketId()),
                engagement.anfrageId());
    }
}
