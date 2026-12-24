package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageStatus;

import java.util.UUID;

public interface PilotAnfrageProtokollPort {

    void protokolliere(
            UUID benutzerId, UUID anfrageId, PilotAnfrageStatus status,
            UUID organisationId, boolean bestehendeMarke);
}
