package ch.sponsorplatz.benutzer;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class KontoLoeschungRegelTest {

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
