package ch.sponsorplatz.organisation;

import java.util.List;
import java.util.UUID;

public interface OrganisationEngagementPort {

    List<EngagementLoeschVorschau> findeFuerLoeschvorschau(UUID organisationId);
}
