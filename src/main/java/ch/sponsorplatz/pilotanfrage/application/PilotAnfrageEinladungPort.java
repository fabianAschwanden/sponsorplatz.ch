package ch.sponsorplatz.pilotanfrage.application;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface PilotAnfrageEinladungPort {

    Optional<PilotAnfrageEinladungBezug> findeFuerToken(String token, Instant jetzt);

    void akzeptiere(UUID einladungId, UUID pilotAnfrageId, Instant jetzt);
}
