package ch.sponsorplatz.pilotanfrage.application;

import java.util.UUID;

public interface PilotEinladungSponsorPort {

    PilotEinladungSponsor ladeGeprueftenMitEditrecht(UUID sponsorOrganisationId, String benutzerEmail);
}
