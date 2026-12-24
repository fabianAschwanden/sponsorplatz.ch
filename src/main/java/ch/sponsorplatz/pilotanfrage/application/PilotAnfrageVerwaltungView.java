package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageStatus;

import java.util.UUID;

public record PilotAnfrageVerwaltungView(
        UUID id,
        PilotAnfrage anfrage,
        PilotAnfrageStatus status,
        String ablehnungsgrund,
        UUID organisationId,
        String bestehendeMarkeName,
        Boolean bestehendeMarkeHatMitglieder) {

    public PilotAnfrageVerwaltungView(
            UUID id, PilotAnfrage anfrage, PilotAnfrageStatus status,
            String ablehnungsgrund, UUID organisationId) {
        this(id, anfrage, status, ablehnungsgrund, organisationId, null, null);
    }
}
