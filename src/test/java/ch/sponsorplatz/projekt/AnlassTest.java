package ch.sponsorplatz.projekt;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AnlassTest {

    @Test
    void nameDatumUndOrtSindPflichtUndWerdenBereinigt() {
        Anlass anlass = new Anlass("  Beispielanlass  ", LocalDate.now().minusDays(1), " Musterdorf ");

        assertThat(anlass.name()).isEqualTo("Beispielanlass");
        assertThat(anlass.datum()).isBefore(LocalDate.now());
        assertThat(anlass.ort()).isEqualTo("Musterdorf");
    }

    @Test
    void fehlenderNameDatumOderOrtWirdAbgewiesen() {
        assertThatThrownBy(() -> new Anlass(" ", LocalDate.now(), "Ort"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Anlass("Name", null, "Ort"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Anlass("Name", LocalDate.now(), " "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
