package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.Partnerbetrieb;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PartnerbetriebAblagePort {

    void speichere(Partnerbetrieb partnerbetrieb);

    Optional<Partnerbetrieb> findeNachId(UUID id);

    List<Partnerbetrieb> findeFuerVorteilsseite(UUID vorteilsseiteId);

    void entferne(UUID id);
}
