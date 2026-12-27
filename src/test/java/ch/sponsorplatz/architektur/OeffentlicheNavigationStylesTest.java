package ch.sponsorplatz.architektur;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class OeffentlicheNavigationStylesTest {

    @Test
    @DisplayName("Die öffentliche Navigation hat eine eigene Gestaltungsregel")
    void oeffentlicheNavigationHatEineGestaltungsregel() throws Exception {
        String css = Files.readString(Path.of("src/main/resources/static/css/hallenboden.css"));
        boolean regelVorhanden = Pattern.compile("(?s)\\.site-nav\\s*\\{[^}]*}")
                .matcher(css)
                .find();

        assertThat(regelVorhanden)
                .as("hallenboden.css muss eine Gestaltungsregel für .site-nav enthalten")
                .isTrue();
    }
}
