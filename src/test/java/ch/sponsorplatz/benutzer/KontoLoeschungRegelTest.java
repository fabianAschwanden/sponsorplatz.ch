package ch.sponsorplatz.benutzer;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KontoLoeschungRegelTest {

    @Test
    void letzteEigentuemerschaftVerhindertLoeschungMitNaechstemSchritt() {
        assertThatThrownBy(() -> KontoLoeschungRegel.pruefeLetzteEigentuemerschaft(true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Eigentümerschaft")
                .hasMessageContaining("Löschung der Organisation");
    }

    @Test
    void pseudonymisiertNameUndEmailUnabhaengigVonGrossschreibung() {
        String text = KontoLoeschungRegel.pseudonymisiere(
                "Max Muster (MAX@example.test)", "Max Muster", "max@example.test");

        assertThat(text).isEqualTo("Gelöschte Person (Gelöschte Person)");
    }

    @Test
    void pseudonymisiertNullNicht() {
        assertThat(KontoLoeschungRegel.pseudonymisiere(null, "Max", "max@example.test")).isNull();
    }
}
