package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt;

import java.util.UUID;
import java.util.Optional;

public interface PilotSponsorProfilPort {

    void erfasseArt(UUID organisationId, PilotSponsorArt sponsorArt);

    Optional<UUID> findeMarkeMitPilotZugang(String name);
}
