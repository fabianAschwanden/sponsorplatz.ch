package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PilotAnfrageVerwaltungAblage {

    List<PilotAnfrageVerwaltungView> findeAlle(PilotAnfrageStatus status);

    Optional<PilotAnfrageVerwaltungView> findeNachIdFuerUpdate(UUID id);

    void speichereEntscheid(
            UUID id, PilotAnfrageStatus status, String grund, UUID organisationId, Instant geaendertAm);
}
