package ch.sponsorplatz.vorteilsseite.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record Beitrag(
        UUID id,
        UUID vorteilsseiteId,
        UUID autorOrganisationId,
        String titel,
        String text,
        LocalDate datum,
        UUID fotoId,
        String fotoAlternativtext,
        Instant erstelltAm,
        Instant geaendertAm) {

    public Beitrag {
        Objects.requireNonNull(id);
        Objects.requireNonNull(vorteilsseiteId);
        Objects.requireNonNull(autorOrganisationId);
        Objects.requireNonNull(datum);
        Objects.requireNonNull(erstelltAm);
        Objects.requireNonNull(geaendertAm);
        if (titel == null || titel.isBlank() || titel.length() > 120
                || text == null || text.isBlank() || text.length() > 1500) {
            throw new IllegalArgumentException("Ein Beitrag benötigt einen Titel und Text innerhalb der erlaubten Länge.");
        }
        titel = titel.strip();
        text = text.strip();
        if (fotoId != null && (fotoAlternativtext == null || fotoAlternativtext.isBlank())) {
            throw new IllegalArgumentException("Ein Foto benötigt einen Alternativtext.");
        }
        if (fotoAlternativtext != null && fotoAlternativtext.length() > 500) {
            throw new IllegalArgumentException("Der Alternativtext darf höchstens 500 Zeichen lang sein.");
        }
        if (fotoAlternativtext != null) {
            fotoAlternativtext = fotoAlternativtext.strip();
        }
    }

    public static List<Beitrag> neuesteDrei(Collection<Beitrag> beitraege) {
        return beitraege.stream()
                .sorted(Comparator.comparing(Beitrag::datum).reversed()
                        .thenComparing(Beitrag::erstelltAm, Comparator.reverseOrder()))
                .limit(3)
                .toList();
    }
}
