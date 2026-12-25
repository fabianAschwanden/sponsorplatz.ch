package ch.sponsorplatz.vorteilsseite.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BeitragTest {

    @Test
    void verlangtTitelUndTextInnerhalbDerGrenzen() {
        assertThatThrownBy(() -> beitrag(" ", "Text", null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> beitrag("Titel", "\n ", null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> beitrag("t".repeat(121), "Text", null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> beitrag("Titel", "t".repeat(1501), null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> beitrag("Titel", "Text", UUID.randomUUID(), " "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void zeigtDieDreiNeuestenZuerstNachDatumDannErstellzeit() {
        Beitrag alt = beitrag("Alt", "Text", null, null,
                LocalDate.of(2026, 12, 23), Instant.parse("2026-12-25T10:00:00Z"));
        Beitrag frueherAmTag = beitrag("Früher erstellt", "Text", null, null,
                LocalDate.of(2026, 12, 25), Instant.parse("2026-12-25T10:00:00Z"));
        Beitrag spaeterAmTag = beitrag("Später erstellt", "Text", null, null,
                LocalDate.of(2026, 12, 25), Instant.parse("2026-12-25T11:00:00Z"));
        Beitrag neueresDatum = beitrag("Neuestes Datum", "Text", null, null,
                LocalDate.of(2026, 12, 26), Instant.parse("2026-12-24T11:00:00Z"));

        assertThat(Beitrag.neuesteDrei(List.of(alt, frueherAmTag, spaeterAmTag, neueresDatum)))
                .extracting(Beitrag::titel)
                .containsExactly("Neuestes Datum", "Später erstellt", "Früher erstellt");
    }

    private static Beitrag beitrag(String titel, String text, UUID fotoId, String alttext) {
        return beitrag(titel, text, fotoId, alttext,
                LocalDate.of(2026, 12, 25), Instant.parse("2026-12-25T10:00:00Z"));
    }

    private static Beitrag beitrag(
            String titel, String text, UUID fotoId, String alttext, LocalDate datum, Instant erstellt) {
        return new Beitrag(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), titel, text, datum,
                fotoId, alttext, erstellt, erstellt);
    }
}
