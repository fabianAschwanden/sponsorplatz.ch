package ch.sponsorplatz.organisation;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrganisationsLoeschauftragView(
        UUID id,
        UUID organisationId,
        String organisationsName,
        String organisationsSlug,
        Instant angefordertAm,
        List<EngagementLoeschVorschau> engagements) {

    public OrganisationsLoeschauftragView {
        engagements = List.copyOf(engagements);
    }
}
