package ch.sponsorplatz.architektur;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class LogPersonendatenTest {

    private static final Pattern AUFRUF = Pattern.compile(
            "\\b(?:log|logger|LOG)\\.(?:trace|debug|info|warn|error)\\s*\\((.*?)\\)\\s*;",
            Pattern.DOTALL);
    private static final Pattern PERSONENDATEN = Pattern.compile(
            "\\bget\\w*(?:Email|Mail|Name|Vorname|Nachname|Anzeigename|Betreff|Telefon)\\s*\\("
                    + "|\\bget(?:Nachricht|RemoteAddr|RemoteAddress)\\s*\\("
                    + "|\\b(?:email|name|betreff|subject|nachricht|message|body|telefon|phone|"
                    + "empfaenger|recipient|ip|adresse|address|domain|ausgefuehrtVon|to|user|username)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern TECHNISCHER_KLASSENNAME =
            Pattern.compile("\\bgetClass\\(\\)\\.get(?:Simple)?Name\\s*\\(");
    private static final Pattern TECHNISCHER_DATEINAME =
            Pattern.compile("\\bgetFileName\\s*\\(");
    private static final Pattern JAVA_TEXT = Pattern.compile(
            // Ausgerollte Schleifen mit possessiven Quantoren: keine Rekursion je Zeichen,
            // sonst StackOverflow bei langen Textblöcken (z. B. im Demo-Seed).
            "\"[^\"\\\\]*+(?:\\\\.[^\"\\\\]*+)*+\"|'[^'\\\\]*+(?:\\\\.[^'\\\\]*+)*+'|/\\*.*?\\*/|//[^\\r\\n]*+",
            Pattern.DOTALL);

    @Test
    @DisplayName("Anwendungslogs enthalten keine Personenangaben oder Subject-Werte")
    void anwendungsprotokolleUebergebenKeinePersonendatenAlsArgumente() throws IOException {
        List<String> fundstellen = new ArrayList<>();
        Path javaOrdner = Path.of("src/main/java");

        try (Stream<Path> dateien = Files.walk(javaOrdner)) {
            for (Path datei : dateien.filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> !p.endsWith(Path.of("ch/sponsorplatz/benutzer/DevSeedRunner.java")))
                    .toList()) {
                pruefeDatei(datei, fundstellen);
            }
        }

        assertThat(fundstellen)
                .as("Logger-Aufrufe dürfen keine dynamischen E-Mail-, Namens-, Formular- oder Adresswerte erhalten")
                .isEmpty();
    }

    private static void pruefeDatei(Path datei, List<String> fundstellen) throws IOException {
        String code = JAVA_TEXT.matcher(Files.readString(datei)).replaceAll(" ");
        Matcher logger = AUFRUF.matcher(code);
        while (logger.find()) {
            // Exception-Klassen und Datei-Basenamen sind technische Diagnosewerte, keine Personennamen.
            String argumente = TECHNISCHER_DATEINAME.matcher(logger.group(1)).replaceAll(" ");
            argumente = TECHNISCHER_KLASSENNAME.matcher(argumente).replaceAll(" ");
            if (PERSONENDATEN.matcher(argumente).find()) {
                int zeile = (int) code.substring(0, logger.start()).chars().filter(c -> c == '\n').count() + 1;
                fundstellen.add(datei + ":" + zeile);
            }
        }
    }
}
