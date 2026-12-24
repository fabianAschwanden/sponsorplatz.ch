package ch.sponsorplatz.pilotanfrage.adapter.out.persistenz;

import ch.sponsorplatz.pilotanfrage.application.PilotPaketEntwurfAblage;
import ch.sponsorplatz.pilotanfrage.domain.PilotPaketEntwurf;
import ch.sponsorplatz.pilotanfrage.domain.PilotPaketEntwurfStatus;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class PilotPaketEntwurfJpaAdapter implements PilotPaketEntwurfAblage {

    private final PilotPaketEntwurfRepository entwuerfe;

    public PilotPaketEntwurfJpaAdapter(PilotPaketEntwurfRepository entwuerfe) {
        this.entwuerfe = entwuerfe;
    }

    @Override
    public void speichere(PilotPaketEntwurf entwurf) {
        entwuerfe.findById(entwurf.id()).ifPresentOrElse(
                entity -> {
                    entity.aktualisiere(entwurf);
                    entwuerfe.save(entity);
                },
                () -> entwuerfe.save(new PilotPaketEntwurfEntity(entwurf)));
    }

    @Override
    public List<PilotPaketEntwurf> findeBereiteFuerOrganisationen(List<UUID> organisationIds) {
        if (organisationIds.isEmpty()) {
            return List.of();
        }
        return entwuerfe.findByOrganisationIdInAndStatusOrderByErstelltAmAsc(
                        organisationIds, PilotPaketEntwurfStatus.BEREIT)
                .stream()
                .map(PilotPaketEntwurfEntity::alsDomain)
                .toList();
    }

    @Override
    public Optional<PilotPaketEntwurf> findeNachIdOrganisationUndStatus(
            UUID entwurfId, UUID organisationId, PilotPaketEntwurfStatus status) {
        return entwuerfe.findByIdAndOrganisationIdAndStatus(entwurfId, organisationId, status)
                .map(PilotPaketEntwurfEntity::alsDomain);
    }
}
