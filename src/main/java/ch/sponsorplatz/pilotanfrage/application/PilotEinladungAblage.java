package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotEinladung;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PilotEinladungAblage {

    long sperreSponsorUndZaehleSeit(UUID sponsorOrganisationId, Instant tagesanfang);

    boolean hatOffeneEinladung(UUID sponsorOrganisationId, String email);

    UUID speichere(PilotEinladung einladung);

    Optional<PilotEinladung> findeNachIdFuerUpdate(UUID id);

    List<PilotEinladung> findeAlleFuerSponsor(UUID sponsorOrganisationId);

    void bereinigeAbgelaufene(Instant jetzt);
}
