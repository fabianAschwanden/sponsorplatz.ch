package ch.sponsorplatz.lead.application;

import java.util.Optional;
import java.util.UUID;

public interface LeadOrganisationPort {

    Optional<UUID> findeIdNachSlug(String slug);

    boolean istDirektesMitglied(String email, UUID organisationId);

    boolean istMitgliedMitBearbeitungsrecht(String email, UUID organisationId);
}
