package ch.sponsorplatz.shared.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OeffentlichPropertiesTest {

    @Test
    @DisplayName("Öffentlich ohne Name oder Anschrift ist gesperrt")
    void oeffentlichOhneBetreiberangabenIstGesperrt() {
        OeffentlichProperties properties = new OeffentlichProperties();
        properties.setOeffentlich(true);
        properties.getBetreiber().setName("Vertraulicher Testname");

        assertThatThrownBy(properties::pruefeOeffentlichschaltung)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Öffentlichschaltung gesperrt")
                .hasMessageNotContaining("Vertraulicher Testname");
    }

    @Test
    @DisplayName("Öffentlich ohne Namen ist gesperrt, auch mit Anschrift")
    void oeffentlichOhneNameIstGesperrt() {
        OeffentlichProperties properties = new OeffentlichProperties();
        properties.setOeffentlich(true);
        properties.getBetreiber().setAnschrift("Beispielweg 1");

        assertThatThrownBy(properties::pruefeOeffentlichschaltung)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Öffentlichschaltung gesperrt");
    }

    @Test
    @DisplayName("Öffentlich mit Name und Anschrift ist erlaubt")
    void oeffentlichMitBetreiberangabenIstErlaubt() {
        OeffentlichProperties properties = new OeffentlichProperties();
        properties.setOeffentlich(true);
        properties.getBetreiber().setName("Betreiber");
        properties.getBetreiber().setAnschrift("Beispielweg 1");

        assertThatCode(properties::pruefeOeffentlichschaltung).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Vorschau ohne Betreiberangaben bleibt erlaubt")
    void vorschauOhneBetreiberangabenBleibtErlaubt() {
        assertThatCode(new OeffentlichProperties()::pruefeOeffentlichschaltung)
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Leerzeichen gelten nicht als Betreiberangaben")
    void leerzeichenGeltenAlsFehlendeAngaben() {
        OeffentlichProperties properties = new OeffentlichProperties();
        properties.setOeffentlich(true);
        properties.getBetreiber().setName(" \t ");
        properties.getBetreiber().setAnschrift("\n ");

        assertThatThrownBy(properties::pruefeOeffentlichschaltung)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Öffentlichschaltung gesperrt");
    }
}
