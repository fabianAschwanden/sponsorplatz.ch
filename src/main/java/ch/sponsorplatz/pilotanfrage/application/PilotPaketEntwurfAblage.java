package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotPaketEntwurf;
import ch.sponsorplatz.pilotanfrage.domain.PilotPaketEntwurfStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PilotPaketEntwurfAblage {

    void speichere(PilotPaketEntwurf entwurf);

    List<PilotPaketEntwurf> findeBereiteFuerOrganisationen(List<UUID> organisationIds);

    Optional<PilotPaketEntwurf> findeNachIdOrganisationUndStatus(
            UUID entwurfId, UUID organisationId, PilotPaketEntwurfStatus status);
}
