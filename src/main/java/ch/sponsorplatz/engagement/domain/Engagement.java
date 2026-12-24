package ch.sponsorplatz.engagement.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record Engagement(
        UUID id,
        UUID anfrageId,
        UUID vereinId,
        UUID sponsorId,
        UUID paketId,
        LocalDate laufzeitVon,
        LocalDate laufzeitBis,
        BigDecimal betragChf,
        EngagementStatus status,
        boolean veroeffentlicht,
        Instant erstelltAm,
        Instant aktualisiertAm,
        List<EngagementGegenleistung> gegenleistungen) {

    public Engagement {
        Objects.requireNonNull(id, "Eine Engagement-ID ist erforderlich.");
        Objects.requireNonNull(anfrageId, "Eine Anfrage ist erforderlich.");
        Objects.requireNonNull(vereinId, "Ein Verein ist erforderlich.");
        Objects.requireNonNull(sponsorId, "Ein Sponsor ist erforderlich.");
        Objects.requireNonNull(paketId, "Ein Paket ist erforderlich.");
        Objects.requireNonNull(status, "Ein Engagement-Status ist erforderlich.");
        Objects.requireNonNull(erstelltAm, "Der Erstellungszeitpunkt ist erforderlich.");
        Objects.requireNonNull(aktualisiertAm, "Der Änderungszeitpunkt ist erforderlich.");
        if (vereinId.equals(sponsorId)) {
            throw new IllegalArgumentException("Verein und Sponsor müssen verschieden sein.");
        }
        if (laufzeitVon != null && laufzeitBis != null && laufzeitBis.isBefore(laufzeitVon)) {
            throw new IllegalArgumentException("Das Laufzeitende darf nicht vor dem Laufzeitbeginn liegen.");
        }
        if (betragChf != null && betragChf.signum() < 0) {
            throw new IllegalArgumentException("Der Betrag darf nicht negativ sein.");
        }
        gegenleistungen = List.copyOf(Objects.requireNonNull(gegenleistungen));
    }

    public Engagement mitVeroeffentlichung(boolean sichtbar, Instant zeitpunkt) {
        return new Engagement(id, anfrageId, vereinId, sponsorId, paketId, laufzeitVon, laufzeitBis,
                betragChf, status, sichtbar, erstelltAm, zeitpunkt, gegenleistungen);
    }
}
