package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.Beitrag;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BeitragAblagePort {

    void speichere(Beitrag beitrag);

    Optional<Beitrag> findeNachId(UUID beitragId);

    List<Beitrag> findeFuerVorteilsseite(UUID vorteilsseiteId);

    void entferne(UUID beitragId);
}
