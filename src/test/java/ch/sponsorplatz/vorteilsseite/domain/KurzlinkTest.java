package ch.sponsorplatz.vorteilsseite.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KurzlinkTest {

    @Test
    void erzeugtAchtZeichenOhneVerwechselbareZeichen() {
        Kurzlink kurzlink = Kurzlink.neu();

        assertThat(kurzlink.wert()).matches("[a-hjkmnp-z2-9]{8}");
    }

    @Test
    void lehntUngueltigeKurzlinksAb() {
        assertThatThrownBy(() -> new Kurzlink("abc01ilo"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
