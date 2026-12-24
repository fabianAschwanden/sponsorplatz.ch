package ch.sponsorplatz.pilotanfrage.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record PilotPaketEntwurf(
        UUID id,
        UUID pilotAnfrageId,
        UUID organisationId,
        String paketname,
        String gegenleistungen,
        PilotPaketEntwurfStatus status,
        Instant erstelltAm,
        Instant uebernommenAm,
        Instant verworfenAm) {

    public PilotPaketEntwurf {
        Objects.requireNonNull(id);
        Objects.requireNonNull(pilotAnfrageId);
        Objects.requireNonNull(organisationId);
        Objects.requireNonNull(status);
        Objects.requireNonNull(erstelltAm);
    }

    public static PilotPaketEntwurf bereit(
            UUID pilotAnfrageId, UUID organisationId, String paketname, String gegenleistungen, Instant erstelltAm) {
        return new PilotPaketEntwurf(
                UUID.randomUUID(), pilotAnfrageId, organisationId, paketname, gegenleistungen,
                PilotPaketEntwurfStatus.BEREIT, erstelltAm, null, null);
    }

    public PilotPaketEntwurf uebernehmen(Instant zeitpunkt) {
        if (status != PilotPaketEntwurfStatus.BEREIT) {
            throw new IllegalStateException("Der Paketentwurf ist nicht mehr verfügbar.");
        }
        return new PilotPaketEntwurf(
                id, pilotAnfrageId, organisationId, paketname, gegenleistungen,
                PilotPaketEntwurfStatus.UEBERNOMMEN, erstelltAm, zeitpunkt, null);
    }

    public PilotPaketEntwurf verwerfen(Instant zeitpunkt) {
        if (status != PilotPaketEntwurfStatus.BEREIT) {
            throw new IllegalStateException("Der Paketentwurf ist nicht mehr verfügbar.");
        }
        return new PilotPaketEntwurf(
                id, pilotAnfrageId, organisationId, paketname, gegenleistungen,
                PilotPaketEntwurfStatus.VERWORFEN, erstelltAm, null, zeitpunkt);
    }
}
