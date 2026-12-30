package ch.sponsorplatz.organisation;

import java.util.UUID;

public interface OrganisationAnlassbilderLoeschungPort {

    void loescheAnlassbilder(UUID organisationId);
}
