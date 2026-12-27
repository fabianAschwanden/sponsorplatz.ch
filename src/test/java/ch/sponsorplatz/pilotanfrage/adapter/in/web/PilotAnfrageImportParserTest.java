package ch.sponsorplatz.pilotanfrage.adapter.in.web;

import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageBereich;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class PilotAnfrageImportParserTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final PilotAnfrageImportParser parser = new PilotAnfrageImportParser(objectMapper);

    @Test
    void parstZeilenUndOrdnetAngabenZu() throws Exception {
        Map<String, Object> zeile = zeile("101", "verein", "Beispielverein", "Muster Person");
        zeile.put("updates", "1");
        zeile.put("status", "angenommen");
        zeile.put("daten", objectMapper.writeValueAsString(Map.of(
                "organisation", Map.of("bereich", "BALLSPORT"),
                "angebot", Map.of(
                        "paketname", "Beispielpaket",
                        "gegenleistungen", List.of(
                                Map.of("label", "Stand am Anlass"),
                                Map.of("label", "Logo auf Website")),
                        "anlass", "Beispielanlass"),
                "kontakt", Map.of("funktion", "Vorstand", "telefon", "0000000000"),
                "unbekannt", "wird ignoriert")));

        var datei = parser.parse(objectMapper.writeValueAsBytes(List.of(zeile)));

        assertThat(datei.fehlerzeilen()).isEmpty();
        assertThat(datei.datensaetze()).hasSize(1);
        var datensatz = datei.datensaetze().getFirst();
        assertThat(datensatz.quellId()).isEqualTo("101");
        assertThat(datensatz.anfrage().rolle()).isEqualTo(PilotAnfrageRolle.VEREIN);
        assertThat(datensatz.anfrage().bereich()).isEqualTo(PilotAnfrageBereich.BALLSPORT);
        assertThat(datensatz.anfrage().vorname()).isEqualTo("Muster");
        assertThat(datensatz.anfrage().nachname()).isEqualTo("Person");
        assertThat(datensatz.anfrage().gegenleistungen()).isEqualTo("Stand am Anlass, Logo auf Website");
        assertThat(datensatz.anfrage().paketname()).isEqualTo("Beispielpaket");
        assertThat(datensatz.anfrage().naechsterAnlass()).isEqualTo("Beispielanlass");
        assertThat(datensatz.anfrage().telefon()).isEqualTo("0000000000");
        assertThat(datensatz.anfrage().updates()).isTrue();
        assertThat(datensatz.quellstatusAbweichend()).isTrue();
        assertThat(datensatz.anfrage().eingereichtAm()).isEqualTo(Instant.parse("2026-12-01T10:15:30Z"));
        assertThat(datensatz.einwilligung().zweck()).isEqualTo("PILOT_ANFRAGE");
    }

    @Test
    void parstPhpMyAdminExportUndToleriertFehlendeZusatzschluessel() throws Exception {
        Map<String, Object> zeile = zeile("202", "sponsor", "Beispielbetrieb", "Einzelname");
        zeile.put("plz", "");
        zeile.put("updates", true);
        zeile.put("daten", objectMapper.writeValueAsString(Map.of(
                "organisation", Map.of("typ", "partner"),
                "interesse", Map.of(
                        "themen", List.of("standaktionen", "newsletter"),
                        "suche", "Vereine",
                        "programme", List.of("Programm A", "Programm B"),
                        "unbekannt", "ignoriert"))));
        List<Object> export = List.of(
                Map.of("type", "header", "version", "5"),
                Map.of("type", "table", "name", "anmeldung", "data", List.of(zeile)));

        var datei = parser.parse(objectMapper.writeValueAsBytes(export));

        assertThat(datei.fehlerzeilen()).isEmpty();
        var anfrage = datei.datensaetze().getFirst().anfrage();
        assertThat(anfrage.rolle()).isEqualTo(PilotAnfrageRolle.SPONSOR);
        assertThat(anfrage.sponsorArt()).isEqualTo(PilotSponsorArt.LOKALER_PARTNER);
        assertThat(anfrage.plz()).isEmpty();
        assertThat(anfrage.vorname()).isEqualTo("-");
        assertThat(anfrage.nachname()).isEqualTo("Einzelname");
        assertThat(anfrage.interessen()).isEqualTo("standaktionen, newsletter");
        assertThat(anfrage.zielgruppe()).isEqualTo("Vereine");
        assertThat(anfrage.programme()).isEqualTo("Programm A, Programm B");
    }

    @Test
    void meldetUnbekannteRolleBereichUndSponsorArtAlsFehlerzeilen() throws Exception {
        Map<String, Object> rolle = zeile("301", "unbekannt", "Beispiel A", "Beispiel Person");
        Map<String, Object> bereich = zeile("302", "verein", "Beispiel B", "Beispiel Person");
        bereich.put("daten", objectMapper.writeValueAsString(
                Map.of("organisation", Map.of("bereich", "UNBEKANNT"))));
        Map<String, Object> sponsorArt = zeile("303", "sponsor", "Beispiel C", "Beispiel Person");
        sponsorArt.put("daten", objectMapper.writeValueAsString(
                Map.of("organisation", Map.of("typ", "UNBEKANNT"))));

        var datei = parser.parse(objectMapper.writeValueAsBytes(List.of(rolle, bereich, sponsorArt)));

        assertThat(datei.datensaetze()).isEmpty();
        assertThat(datei.fehlerzeilen())
                .extracting("quellId")
                .containsExactly("301", "302", "303");
        assertThat(datei.fehlerzeilen())
                .extracting("meldungsschluessel")
                .containsExactly(
                        "admin.pilotanfragen.import.fehler.rolle",
                        "admin.pilotanfragen.import.fehler.bereich",
                        "admin.pilotanfragen.import.fehler.sponsorart");
    }

    @Test
    void meldetFehlendenBereichUndSponsorArtAlsFehlerzeilen() throws Exception {
        Map<String, Object> bereich = zeile("304", "verein", "Beispielverein", "Beispiel Person");
        Map<String, Object> sponsorArt = zeile("305", "sponsor", "Beispielbetrieb", "Beispiel Person");

        var datei = parser.parse(objectMapper.writeValueAsBytes(List.of(bereich, sponsorArt)));

        assertThat(datei.datensaetze()).isEmpty();
        assertThat(datei.fehlerzeilen())
                .extracting("quellId")
                .containsExactly("304", "305");
        assertThat(datei.fehlerzeilen())
                .extracting("meldungsschluessel")
                .containsExactly(
                        "admin.pilotanfragen.import.fehler.bereich",
                        "admin.pilotanfragen.import.fehler.sponsorart");
    }

    @Test
    void kuerztGegenleistungenUndMeldetAndereUeberlangeWerte() throws Exception {
        String lang = IntStream.range(0, 1200).mapToObj(index -> "x").collect(Collectors.joining());
        Map<String, Object> zeile = zeile("401", "verein", "Beispielverein", "Muster Person");
        zeile.put("daten", objectMapper.writeValueAsString(
                Map.of(
                        "organisation", Map.of("bereich", "BALLSPORT"),
                        "angebot", Map.of("gegenleistungen", List.of(Map.of("label", lang))))));
        Map<String, Object> zuLang = zeile("402", "verein", "x".repeat(151), "Muster Person");

        var datei = parser.parse(objectMapper.writeValueAsBytes(List.of(zeile, zuLang)));

        assertThat(datei.datensaetze()).hasSize(1);
        assertThat(datei.datensaetze().getFirst().anfrage().gegenleistungen()).hasSize(1000);
        assertThat(datei.fehlerzeilen()).singleElement()
                .extracting("quellId").isEqualTo("402");
    }

    @Test
    void weistZeilenumbruchInQuellIdAbOhneIhnInDerVorschauAnzuzeigen() throws Exception {
        Map<String, Object> zeile = zeile("501\n502", "verein", "Beispielverein", "Muster Person");

        var datei = parser.parse(objectMapper.writeValueAsBytes(List.of(zeile)));

        assertThat(datei.datensaetze()).isEmpty();
        assertThat(datei.fehlerzeilen()).singleElement()
                .extracting("quellId").isEqualTo("—");
    }

    private Map<String, Object> zeile(String id, String rolle, String organisation, String kontaktname) {
        return new java.util.LinkedHashMap<>(Map.ofEntries(
                Map.entry("id", id),
                Map.entry("erstellt_am", "2026-12-01 10:15:30"),
                Map.entry("rolle", rolle),
                Map.entry("organisation", organisation),
                Map.entry("plz", "8000"),
                Map.entry("ort", "Beispielort"),
                Map.entry("kontakt_name", kontaktname),
                Map.entry("email", "kontakt@example.org"),
                Map.entry("updates", "0"),
                Map.entry("einwilligung_am", "2026-12-01 10:16:00"),
                Map.entry("einwilligung_text", "Beispielwortlaut"),
                Map.entry("daten", "{}")));
    }
}
