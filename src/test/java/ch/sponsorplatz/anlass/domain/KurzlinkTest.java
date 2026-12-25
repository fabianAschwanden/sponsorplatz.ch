package ch.sponsorplatz.anlass.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class KurzlinkTest {

    @Test
    void akzeptiertNurNichtErratbarenLinkMitErwartetemFormat() {
        Kurzlink kurzlink = new Kurzlink("0123456789abcdefghijklmN");

        assertThat(kurzlink.wert()).hasSize(24);
        assertThatIllegalArgumentException().isThrownBy(() -> new Kurzlink("sommerfest"));
    }
}
