package ch.sponsorplatz.anlass.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class LosnummerTest {

    @Test
    void bewahrtAuchFuehrendeNullen() {
        Losnummer nummer = new Losnummer("000000000042");

        assertThat(nummer.wert()).isEqualTo("000000000042");
        assertThatIllegalArgumentException().isThrownBy(() -> new Losnummer("42"));
    }
}
