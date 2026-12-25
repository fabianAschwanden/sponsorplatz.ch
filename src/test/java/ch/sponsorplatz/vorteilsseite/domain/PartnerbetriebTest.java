package ch.sponsorplatz.vorteilsseite.domain;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PartnerbetriebTest {

    @Test
    void verlangtNameOrtUndVorteil() {
        assertThatThrownBy(() -> new Partnerbetrieb(
                UUID.randomUUID(), UUID.randomUUID(), " ", "Beispielort", "Ein Vorteil", null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Partnerbetrieb(
                UUID.randomUUID(), UUID.randomUUID(), "Beispielbetrieb", "", "Ein Vorteil", null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Partnerbetrieb(
                UUID.randomUUID(), UUID.randomUUID(), "Beispielbetrieb", "Beispielort", null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void erlaubtNurHttpsLinksMitHostUndOhneBenutzerangaben() {
        assertThat(new Partnerbetrieb(
                UUID.randomUUID(), UUID.randomUUID(), "Beispielbetrieb", "Beispielort", "Ein Vorteil",
                "https://example.test/angebot?quelle=beispiel", null).link())
                .isEqualTo("https://example.test/angebot?quelle=beispiel");

        assertThatThrownBy(() -> new Partnerbetrieb(
                UUID.randomUUID(), UUID.randomUUID(), "Beispielbetrieb", "Beispielort", "Ein Vorteil",
                "http://example.test/angebot", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Partnerbetrieb(
                UUID.randomUUID(), UUID.randomUUID(), "Beispielbetrieb", "Beispielort", "Ein Vorteil",
                "https://", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Partnerbetrieb(
                UUID.randomUUID(), UUID.randomUUID(), "Beispielbetrieb", "Beispielort", "Ein Vorteil",
                "https://name@beispiel.test/angebot", null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
