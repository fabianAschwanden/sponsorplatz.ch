package ch.sponsorplatz.pilotanfrage.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record PilotEinladung(
        UUID id,
        UUID sponsorOrganisationId,
        String vereinsName,
        String email,
        String nachricht,
        String tokenHash,
        Instant erstelltAm,
        Instant gueltigBis,
        PilotEinladungStatus status,
        UUID pilotAnfrageId) {

    public PilotEinladung {
        Objects.requireNonNull(id);
        Objects.requireNonNull(sponsorOrganisationId);
        Objects.requireNonNull(vereinsName);
        Objects.requireNonNull(erstelltAm);
        Objects.requireNonNull(gueltigBis);
        Objects.requireNonNull(status);
    }

    public boolean istOffen(Instant jetzt) {
        return status == PilotEinladungStatus.OFFEN && jetzt.isBefore(gueltigBis);
    }

    public PilotEinladung akzeptiere(UUID anfrageId, Instant jetzt) {
        if (!istOffen(jetzt)) {
            throw new IllegalStateException("Die Einladung ist nicht mehr offen.");
        }
        return new PilotEinladung(id, sponsorOrganisationId, vereinsName, null, nachricht, null,
                erstelltAm, gueltigBis, PilotEinladungStatus.ANGENOMMEN, anfrageId);
    }

    public PilotEinladung zieheZurueck() {
        pruefeOffen();
        return new PilotEinladung(id, sponsorOrganisationId, vereinsName, null, nachricht, null,
                erstelltAm, gueltigBis, PilotEinladungStatus.ZURUECKGEZOGEN, null);
    }

    public PilotEinladung laufeAb() {
        if (status != PilotEinladungStatus.OFFEN) {
            return this;
        }
        return new PilotEinladung(id, sponsorOrganisationId, vereinsName, null, nachricht, null,
                erstelltAm, gueltigBis, PilotEinladungStatus.ABGELAUFEN, null);
    }

    public static boolean tageslimitErreicht(long anzahlHeute, int tageslimit) {
        if (anzahlHeute < 0 || tageslimit < 1) {
            throw new IllegalArgumentException("Das Tageslimit muss mindestens eine Einladung erlauben.");
        }
        return anzahlHeute >= tageslimit;
    }

    private void pruefeOffen() {
        if (status != PilotEinladungStatus.OFFEN || email == null || tokenHash == null) {
            throw new IllegalStateException("Die Einladung ist nicht mehr offen.");
        }
    }
}
