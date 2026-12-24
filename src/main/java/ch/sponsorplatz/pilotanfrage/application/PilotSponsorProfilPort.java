package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt;

import java.util.UUID;

public interface PilotSponsorProfilPort {

    void erfasseArt(UUID organisationId, PilotSponsorArt sponsorArt);
}
