package ch.sponsorplatz.vorteilsseite.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record Vorteilsseite(
        UUID id,
        UUID vereinId,
        UUID partnerId,
        Kurzlink kurzlink,
        boolean partnerinMitNamen,
        VorteilsseiteStatus status,
        Instant freigabeVereinAm,
        Instant freigabePartnerAm,
        String einloesenSchritte,
        List<Vorteil> vorteile) {

    public Vorteilsseite {
        Objects.requireNonNull(id);
        Objects.requireNonNull(vereinId);
        Objects.requireNonNull(partnerId);
        Objects.requireNonNull(kurzlink);
        Objects.requireNonNull(status);
        vorteile = List.copyOf(vorteile);
        if (status == VorteilsseiteStatus.FREIGEGEBEN
                && (freigabeVereinAm == null || freigabePartnerAm == null)) {
            throw new IllegalArgumentException("Eine Vorteilsseite braucht beide Freigaben.");
        }
        if (vorteile.stream().anyMatch(vorteil -> !vorteil.vorteilsseiteId().equals(id))) {
            throw new IllegalArgumentException("Ein Vorteil gehört zu einer anderen Vorteilsseite.");
        }
    }

    public boolean darfPartnerinMitNamenNennen() {
        return partnerinMitNamen && freigabeVereinAm != null && freigabePartnerAm != null;
    }
}
