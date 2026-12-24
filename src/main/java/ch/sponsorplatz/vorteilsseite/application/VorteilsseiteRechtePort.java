package ch.sponsorplatz.vorteilsseite.application;

import java.util.UUID;

public interface VorteilsseiteRechtePort {

    boolean kannOrganisationBearbeiten(UUID organisationId);
}
