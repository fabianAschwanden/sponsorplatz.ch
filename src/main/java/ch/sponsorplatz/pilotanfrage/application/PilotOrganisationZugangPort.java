package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;

import java.time.Instant;
import java.util.UUID;

public interface PilotOrganisationZugangPort {

    UUID erstelleOrganisationUndLadeEin(
            PilotAnfrage anfrage, UUID benutzerId, Instant zeitpunkt, UUID bestehendeMarkeId);

    void erneuereEinladung(UUID organisationId, String email, UUID benutzerId);
}
