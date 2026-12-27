package ch.sponsorplatz.pilotanfrage.adapter.in.web;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class PilotFormCssTest {

    @Test
    void jedeKlasseImPilotFormularIstImEingebundenenHallenbodenGestaltet() throws IOException {
        String formular = lese("templates/pilotanfrage/formular.html");
        String fragment = lese("templates/fragments/oeffentlich.html");
        String css = lese("static/css/hallenboden.css");
        Pattern klasseAttribut = Pattern.compile("class=\"([^\"]+)\"");
        String selektorBeginn = "(?m)(?:^|[\\s,])\\.%s(?![\\w-])";
        List<String> ungestalteteKlassen = new ArrayList<>();

        assertThat(fragment).contains("/css/hallenboden.css");
        var klassen = klasseAttribut.matcher(formular);
        while (klassen.find()) {
            for (String klasse : klassen.group(1).split("\\s+")) {
                if (!Pattern.compile(String.format(selektorBeginn, Pattern.quote(klasse)))
                        .matcher(css).find()) {
                    ungestalteteKlassen.add(klasse);
                }
            }
        }

        assertThat(ungestalteteKlassen).isEmpty();
    }

    private String lese(String pfad) throws IOException {
        try (var eingabe = new ClassPathResource(pfad).getInputStream()) {
            return new String(eingabe.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
