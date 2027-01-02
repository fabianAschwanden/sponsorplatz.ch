package ch.sponsorplatz.architektur;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class DesignsystemLintTest {

    private static final Path RESSOURCEN = Path.of("src/main/resources");
    private static final Path VORLAGEN = RESSOURCEN.resolve("templates");
    private static final Path DESIGN_SYSTEM = RESSOURCEN.resolve("static/css/designsystem.css");
    private static final List<Path> STYLESHEETS = List.of(
            RESSOURCEN.resolve("static/css/main.css"),
            RESSOURCEN.resolve("static/css/dashboard.css"),
            DESIGN_SYSTEM);
    private static final Pattern FESTE_FARBE =
            Pattern.compile("(?i)#[0-9a-f]{3,8}\\b|\\b(?:rgb|rgba|hsl|hsla)\\s*\\(");
    private static final Pattern ALTE_SCHRIFT =
            Pattern.compile("(?i)\\b(?:Cambria|Inter|Calibri|Georgia)\\b");
    private static final Pattern ALTES_LOGO =
            Pattern.compile("(?i)(?:images/logo/(?:icon|wordmark)-[^\\s\"')]+|dash-logo-(?:mark|icon))");
    private static final Pattern QR_CODE =
            Pattern.compile("(?s)<svg\\b(?=[^>]*\\bclass=\"qr\")[^>]*>.*?</svg>");
    private static final List<String> VORLAGEN_MIT_FESTEN_FARBEN = List.of(
            "anfrage/rechnung-pdf.html",
            "anfrage/vertrag-pdf.html",
            "vorteilsseite/plakat.html",
            "shared/mail/email.html");

    @Test
    @DisplayName("Gestaltungsseiten verwenden weder feste Farben noch alte Schriften oder Logos")
    void gestaltungsseitenVerwendenNurDasDesignsystem() throws IOException {
        List<String> fundstellen = new ArrayList<>();

        for (Path stylesheet : STYLESHEETS) {
            pruefeDatei(stylesheet, Files.readString(stylesheet), fundstellen,
                    stylesheet.equals(DESIGN_SYSTEM), false);
        }

        try (Stream<Path> dateien = Files.walk(VORLAGEN)) {
            for (Path vorlage : dateien.filter(p -> p.toString().endsWith(".html")).sorted().toList()) {
                String relativ = VORLAGEN.relativize(vorlage).toString().replace('\\', '/');
                String inhalt = Files.readString(vorlage);
                if (inhalt.contains("/css/main.css")
                        && !inhalt.contains("fragments/styles :: styles")
                        && !(inhalt.contains("/css/farben.css")
                        && inhalt.contains("/css/designsystem.css"))) {
                    fundstellen.add(vorlage + " lädt main.css ohne die gemeinsamen Farb- und Schrift-Tokens");
                }
                inhalt = QR_CODE.matcher(inhalt).replaceAll("");
                pruefeDatei(vorlage, inhalt, fundstellen, false,
                        VORLAGEN_MIT_FESTEN_FARBEN.contains(relativ));
            }
        }

        assertThat(fundstellen)
                .as("Feste Gestaltungswerte durch Tokens ersetzen; Ausnahmen: "
                        + "Rechnungs-/Vertrags-PDF und Plakat sind Druckvorlagen; "
                        + "die Mailvorlage verwendet feste Farben für Mailprogramme; "
                        + "das QR-SVG in vorteilsseite/index.html behält Schwarz/Weiss als Scan-Daten.")
                .isEmpty();
    }

    private void pruefeDatei(Path datei, String inhalt, List<String> fundstellen,
                             boolean festeFarbenInTokensErlaubt, boolean druckfarbenErlaubt) {
        String[] zeilen = inhalt.split("\\R", -1);
        for (int i = 0; i < zeilen.length; i++) {
            String zeile = zeilen[i];
            boolean tokenDefinition = festeFarbenInTokensErlaubt
                    && zeile.matches("\\s*--[\\w-]+\\s*:.*");
            if (FESTE_FARBE.matcher(zeile).find() && !tokenDefinition && !druckfarbenErlaubt) {
                fundstellen.add(datei + ":" + (i + 1) + " feste Farbe");
            }
            if (ALTE_SCHRIFT.matcher(zeile).find()) {
                fundstellen.add(datei + ":" + (i + 1) + " alte Schrift");
            }
            if (ALTES_LOGO.matcher(zeile).find()) {
                fundstellen.add(datei + ":" + (i + 1) + " altes Logo");
            }
        }
    }
}
