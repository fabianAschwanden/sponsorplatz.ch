package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.Einwilligung;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageStatus;

import java.time.Instant;
import java.util.UUID;

public interface PilotAnfrageAblage {

    UUID speichereOderAktualisiere(PilotAnfrage anfrage, Einwilligung einwilligung, Instant jetzt);

    default UUID speichereOderAktualisiere(
            PilotAnfrage anfrage, Einwilligung einwilligung, Instant jetzt, PilotAnfrageStatus startStatus) {
        return speichereOderAktualisiere(anfrage, einwilligung, jetzt);
    }

    default UUID speichereOderAktualisiere(
            PilotAnfrage anfrage, Einwilligung einwilligung, Instant jetzt,
            PilotAnfrageStatus startStatus, UUID eingeladenVonSponsorId) {
        return speichereOderAktualisiere(anfrage, einwilligung, jetzt, startStatus);
    }
}
