package ch.sponsorplatz.sponsorart.application;

import java.util.Optional;
import java.util.UUID;

public interface SponsorOrganisationPort {

    Optional<OrganisationDaten> findeNachSlug(String slug);

    Optional<OrganisationDaten> findeNachId(UUID organisationId);

    boolean istMarke(UUID organisationId);

    boolean kannBearbeiten(UUID benutzerId, UUID organisationId);

    boolean istPlattformAdmin(UUID benutzerId);

    record OrganisationDaten(UUID id, String slug, String name, boolean sponsor) {
    }
}
