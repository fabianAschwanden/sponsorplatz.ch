package ch.sponsorplatz.projekt;

import ch.sponsorplatz.organisation.VereinsSportart;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SuchbegriffParserTest {

    private final SuchbegriffParser parser = new SuchbegriffParser();

    @Test
    void erkenntSportartUndOrtUndEntferntFuellwoerter() {
        SuchbegriffParser.Ergebnis ergebnis = parser.parse("Volleyballclub in Baden");

        assertThat(ergebnis.sportart()).isEqualTo(VereinsSportart.BALLSPORT);
        assertThat(ergebnis.postleitzahlen()).contains("5400");
        assertThat(ergebnis.freitext()).isEmpty();
        assertThat(ergebnis.filter()).extracting(SuchbegriffParser.Filter::art)
                .containsExactly(SuchbegriffParser.Art.SPORTART, SuchbegriffParser.Art.ORT);
    }

    @Test
    void erkenntSportnamenInVierSprachenMitUmlautVariantenUndVereinsendung() {
        assertThat(parser.parse("Gymnastique").sportart()).isEqualTo(VereinsSportart.TURNEN_GYMNASTIK);
        assertThat(parser.parse("Zuerich Turnen").postleitzahlen()).contains("8001");
        assertThat(parser.parse("Volleyball-Verein").sportart()).isEqualTo(VereinsSportart.BALLSPORT);
    }

    @Test
    void erkenntPostleitzahlUndLaesstUebrigeWoerterImVolltext() {
        SuchbegriffParser.Ergebnis ergebnis = parser.parse("Turnen in 5400 Vereinsfest");

        assertThat(ergebnis.sportart()).isEqualTo(VereinsSportart.TURNEN_GYMNASTIK);
        assertThat(ergebnis.postleitzahlen()).containsExactly("5400");
        assertThat(ergebnis.freitext()).isEqualTo("Vereinsfest");
    }

    @Test
    void leereOderUnbekannteEingabeErzeugtKeineFilter() {
        assertThat(parser.parse("").sportart()).isNull();
        assertThat(parser.parse("unbekannt").filter()).isEmpty();
        assertThat(parser.parse(null).freitext()).isEmpty();
    }

    @Test
    void entfernbarerFilterBewahrtAndereErkennungenUndVolltext() {
        SuchbegriffParser.Ergebnis ergebnis = parser.parse("Volleyballclub in Baden Fest");
        SuchbegriffParser.Filter sport = ergebnis.filter().getFirst();
        SuchbegriffParser.Filter ort = ergebnis.filter().getLast();

        assertThat(ergebnis.suchbegriffOhne(sport)).isEqualTo("in Baden Fest");
        assertThat(ergebnis.suchbegriffOhne(ort)).isEqualTo("Volleyballclub in Fest");
    }
}
