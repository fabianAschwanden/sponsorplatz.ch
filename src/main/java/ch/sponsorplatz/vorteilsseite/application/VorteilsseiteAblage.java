package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.Vorteilsseite;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VorteilsseiteAblage {

    void speichere(Vorteilsseite seite);

    Optional<VorteilsseiteDaten> findeNachKurzlink(String kurzlink);

    Optional<VorteilsseiteOrganisation> findeOrganisationNachSlug(String slug);

    List<VorteilsseiteDaten> findeFuerOrganisation(UUID organisationId);

    boolean existiertFuerVerein(UUID vereinId);
}
