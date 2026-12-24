package ch.sponsorplatz.organisation;

import java.util.UUID;

public interface OrganisationLoeschungProtokollPort {

    void pseudonymisiere(UUID organisationId, String organisationsName);
}
