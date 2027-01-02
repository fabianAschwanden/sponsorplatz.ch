package ch.sponsorplatz.shared.mail;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class MailInhaltRegelnTest {

    private static final Pattern FORMELLE_ANREDE =
            Pattern.compile("\\b(?:Sie|Ihnen|Ihr|Ihre|Ihren|Ihrem|Ihrer|Ihres)\\b");
    private static final Pattern EXTERNE_RESSOURCE =
            Pattern.compile("(?is)(?:\\bsrc\\s*=\\s*[\"']\\s*(?:https?:)?//|url\\(\\s*[\"']?\\s*(?:https?:)?//)");
    private static final Pattern HTML_IM_JAVA = Pattern.compile(
            "(?is)(?:\"\"\"\\s*|\"(?:\\\\.|[^\"\\\\])*?)<\\s*/?\\s*(?:html|body|table|div|p|h[1-6]|a)\\b");

    @Test
    void mailtexteVerwendenKeineFormelleAnrede() throws IOException {
        try (Stream<Path> dateien = Files.list(Path.of("src/main/resources"))) {
            dateien.filter(path -> path.getFileName().toString().matches("messages.*\\.properties"))
                    .forEach(this::pruefeMailtexte);
        }
    }

    @Test
    void mailvorlagenLadenKeineExternenRessourcenUndMaskierenMitThymeleaf() throws IOException {
        try (Stream<Path> dateien = Files.walk(Path.of("src/main/resources/templates/shared/mail"))) {
            dateien.filter(Files::isRegularFile).forEach(datei -> {
                String inhalt = lese(datei);
                assertThat(inhalt).doesNotContain("th:utext");
                assertThat(inhalt).doesNotMatch(EXTERNE_RESSOURCE);
            });
        }
    }

    @Test
    void mailversandEnthaeltKeinHtmlImJavaCode() throws IOException {
        try (Stream<Path> dateien = Files.walk(Path.of("src/main/java"))) {
            dateien.filter(path -> path.toString().endsWith(".java"))
                    .filter(this::enthaeltMailCode)
                    .forEach(datei -> assertThat(lese(datei))
                            .as("Mail-Markup gehört in die Thymeleaf-Vorlage, nicht in %s", datei)
                            .doesNotMatch(HTML_IM_JAVA));
        }
    }

    private void pruefeMailtexte(Path datei) {
        lese(datei).lines()
                .filter(zeile -> !zeile.startsWith("#") && zeile.contains("="))
                .filter(zeile -> istMailSchluessel(zeile.substring(0, zeile.indexOf('='))))
                .forEach(zeile -> assertThat(zeile.substring(zeile.indexOf('=') + 1))
                        .as("Mailtext in %s", datei)
                        .doesNotMatch(FORMELLE_ANREDE));
    }

    private boolean enthaeltMailCode(Path datei) {
        String inhalt = lese(datei);
        return inhalt.contains("MailNachricht") || inhalt.contains("MailVersand") || inhalt.contains(".sende(");
    }

    private static boolean istMailSchluessel(String schluessel) {
        return schluessel.startsWith("mail.") || schluessel.contains(".mail.");
    }

    private static String lese(Path datei) {
        try {
            return Files.readString(datei, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Datei kann nicht gelesen werden: " + datei, e);
        }
    }
}
