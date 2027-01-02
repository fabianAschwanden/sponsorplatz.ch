package ch.sponsorplatz.architektur;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Das Zeichen der Startseite steht auf jeder Seite als Browser-Icon, aus einer einzigen Quelle. */
@SpringBootTest
@AutoConfigureMockMvc
class BrowserIconTest {

    private static final Path VORLAGEN = Path.of("src", "main", "resources", "templates");
    private static final Path FRAGMENT = VORLAGEN.resolve(Path.of("fragments", "icons.html"));

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Nur das Fragment nennt Browser-Icons, keine Seite verlinkt sie selbst")
    void eineQuelle() throws IOException {
        try (Stream<Path> dateien = Files.walk(VORLAGEN)) {
            assertThat(dateien.filter(p -> p.toString().endsWith(".html")).filter(p -> !p.equals(FRAGMENT)).toList())
                    .allSatisfy(p -> assertThat(Files.readString(p)).as(p.toString())
                            .doesNotContain("rel=\"icon\"", "apple-touch-icon", "favicon"));
        }
    }

    @Test
    @DisplayName("Startseite und Anmeldung nennen alle Icons, und sie sind ohne Anmeldung abrufbar")
    void ohneAnmeldungAbrufbar() throws Exception {
        for (String seite : new String[] {"/", "/login"}) {
            String html = mockMvc.perform(get(seite)).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            Matcher icon = Pattern.compile("<link rel=\"(?:icon|apple-touch-icon)\"[^>]*href=\"([^\"]+)\"").matcher(html);
            int anzahl = 0;
            while (icon.find()) {
                anzahl++;
                mockMvc.perform(get(icon.group(1))).andExpect(status().isOk());
            }
            assertThat(anzahl).as(seite).isEqualTo(3);
        }
    }
}
