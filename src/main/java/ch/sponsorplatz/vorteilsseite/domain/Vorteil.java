package ch.sponsorplatz.vorteilsseite.domain;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public record Vorteil(
        UUID id,
        UUID vorteilsseiteId,
        VorteilArt art,
        String titel,
        String kurztext,
        VorteilZielgruppe zielgruppe,
        String hinweisPartnerin,
        String hinweisAnderswo,
        LocalDate gueltigBis,
        int position) {

    public Vorteil {
        Objects.requireNonNull(id);
        Objects.requireNonNull(vorteilsseiteId);
        Objects.requireNonNull(art);
        Objects.requireNonNull(zielgruppe);
        if (titel == null || titel.isBlank() || kurztext == null || kurztext.isBlank()
                || hinweisPartnerin == null || hinweisPartnerin.isBlank()
                || hinweisAnderswo == null || hinweisAnderswo.isBlank() || position < 0) {
            throw new IllegalArgumentException("Ein Vorteil benötigt Titel, Texte und eine gültige Reihenfolge.");
        }
    }

    public boolean istGueltigAm(LocalDate datum) {
        return gueltigBis == null || !gueltigBis.isBefore(datum);
    }
}
