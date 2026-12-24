package ch.sponsorplatz.pilotanfrage.application;

import java.util.UUID;

public interface PilotPaketEntwurfRechtePort {

    boolean kannOrganisationSehen(String email, UUID organisationId);

    boolean kannOrganisationBearbeiten(String email, UUID organisationId);
}
