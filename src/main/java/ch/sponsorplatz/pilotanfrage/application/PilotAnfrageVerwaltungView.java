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
        Boolean bestehendeMarkeHatMitglieder,
        Boolean bestehendeMarkeHatOffeneEinladungen,
        UUID eingeladenVonSponsorId,
        String eingeladenVonSponsorName,
        String herkunft,
        String bestehendeOrganisationName) {

    public PilotAnfrageVerwaltungView(
            UUID id, PilotAnfrage anfrage, PilotAnfrageStatus status,
            String ablehnungsgrund, UUID organisationId, String bestehendeMarkeName,
            Boolean bestehendeMarkeHatMitglieder, Boolean bestehendeMarkeHatOffeneEinladungen,
            UUID eingeladenVonSponsorId, String eingeladenVonSponsorName, String herkunft) {
        this(id, anfrage, status, ablehnungsgrund, organisationId, bestehendeMarkeName,
                bestehendeMarkeHatMitglieder, bestehendeMarkeHatOffeneEinladungen,
                eingeladenVonSponsorId, eingeladenVonSponsorName, herkunft, null);
    }

    public PilotAnfrageVerwaltungView(
            UUID id, PilotAnfrage anfrage, PilotAnfrageStatus status,
            String ablehnungsgrund, UUID organisationId) {
        this(id, anfrage, status, ablehnungsgrund, organisationId, null, null, null,
                null, null, null, null);
    }

    public PilotAnfrageVerwaltungView(
            UUID id, PilotAnfrage anfrage, PilotAnfrageStatus status,
            String ablehnungsgrund, UUID organisationId, String bestehendeMarkeName,
            Boolean bestehendeMarkeHatMitglieder) {
        this(id, anfrage, status, ablehnungsgrund, organisationId, bestehendeMarkeName,
                bestehendeMarkeHatMitglieder, null, null, null, null, null);
    }

    public PilotAnfrageVerwaltungView(
            UUID id, PilotAnfrage anfrage, PilotAnfrageStatus status,
            String ablehnungsgrund, UUID organisationId, String bestehendeMarkeName,
            Boolean bestehendeMarkeHatMitglieder, Boolean bestehendeMarkeHatOffeneEinladungen) {
        this(id, anfrage, status, ablehnungsgrund, organisationId, bestehendeMarkeName,
                bestehendeMarkeHatMitglieder, bestehendeMarkeHatOffeneEinladungen,
                null, null, null, null);
    }

    public PilotAnfrageVerwaltungView(
            UUID id, PilotAnfrage anfrage, PilotAnfrageStatus status,
            String ablehnungsgrund, UUID organisationId, UUID eingeladenVonSponsorId,
            String eingeladenVonSponsorName) {
        this(id, anfrage, status, ablehnungsgrund, organisationId, null, null,
                null, eingeladenVonSponsorId, eingeladenVonSponsorName, null, null);
    }
}
