package ch.sponsorplatz.pilotanfrage.adapter.in.web;

import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportDatei;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportDatensatz;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportFehler;
import ch.sponsorplatz.pilotanfrage.domain.Einwilligung;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageBereich;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import ch.sponsorplatz.pilotanfrage.domain.PilotEinwilligungstext;
import ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.DateTimeException;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Component
public class PilotAnfrageImportParser {

    private static final DateTimeFormatter UTC_DATUM = new DateTimeFormatterBuilder()
            .appendPattern("uuuu-MM-dd HH:mm:ss")
            .toFormatter(Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);
    private static final Pattern PLZ_MUSTER = Pattern.compile("[1-9][0-9]{3}");
    private static final Pattern EMAIL_MUSTER = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
    private final ObjectMapper objectMapper;

    public PilotAnfrageImportParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public PilotAnfrageImportDatei parse(byte[] inhalt) {
        JsonNode wurzel;
        try {
            wurzel = objectMapper.readTree(inhalt);
        } catch (IOException ex) {
            throw new PilotAnfrageImportDateiException("admin.pilotanfragen.import.fehler.json");
        }

        List<JsonNode> zeilen = findeZeilen(wurzel);
        if (zeilen.isEmpty()) {
            throw new PilotAnfrageImportDateiException("admin.pilotanfragen.import.fehler.leer");
        }

        List<PilotAnfrageImportDatensatz> datensaetze = new ArrayList<>();
        List<PilotAnfrageImportFehler> fehlerzeilen = new ArrayList<>();
        for (JsonNode zeile : zeilen) {
            String quellId = quellId(zeile);
            String organisationsName = organisationsName(zeile);
            try {
                datensaetze.add(parseZeile(zeile));
            } catch (ImportZeilenFehler ex) {
                fehlerzeilen.add(new PilotAnfrageImportFehler(
                        quellId, organisationsName, ex.meldungsschluessel));
            }
        }
        return new PilotAnfrageImportDatei(datensaetze, fehlerzeilen);
    }

    private List<JsonNode> findeZeilen(JsonNode wurzel) {
        if (wurzel == null || !wurzel.isArray()) {
            throw new PilotAnfrageImportDateiException("admin.pilotanfragen.import.fehler.format");
        }
        boolean phpMyAdmin = false;
        for (JsonNode eintrag : wurzel) {
            if (eintrag.isObject() && "table".equalsIgnoreCase(text(eintrag.get("type")))) {
                phpMyAdmin = true;
                if (!"anmeldung".equalsIgnoreCase(text(eintrag.get("name")))) {
                    continue;
                }
                JsonNode daten = eintrag.get("data");
                if (daten == null || !daten.isArray()) {
                    throw new PilotAnfrageImportDateiException("admin.pilotanfragen.import.fehler.format");
                }
                List<JsonNode> zeilen = new ArrayList<>();
                daten.forEach(zeilen::add);
                return zeilen;
            }
        }
        if (phpMyAdmin) {
            throw new PilotAnfrageImportDateiException("admin.pilotanfragen.import.fehler.format");
        }
        List<JsonNode> zeilen = new ArrayList<>();
        wurzel.forEach(zeilen::add);
        return zeilen;
    }

    private PilotAnfrageImportDatensatz parseZeile(JsonNode zeile) {
        if (!zeile.isObject()) {
            throw fehler("admin.pilotanfragen.import.fehler.zeile");
        }
        String quellId = roheQuellId(zeile);
        if (quellId.isBlank() || quellId.codePoints().anyMatch(Character::isISOControl)) {
            throw fehler("admin.pilotanfragen.import.fehler.quellid");
        }
        pruefeLaenge(quellId, 20);

        JsonNode daten = daten(zeile);
        JsonNode organisation = objekt(daten.get("organisation"));
        JsonNode angebot = objekt(daten.get("angebot"));
        JsonNode interesse = objekt(daten.get("interesse"));
        JsonNode kontakt = objekt(daten.get("kontakt"));

        PilotAnfrageRolle rolle = rolle(text(zeile.get("rolle")));
        String organisationsName = ersterWert(text(organisation.get("name")), text(zeile.get("organisation")));
        if (organisationsName.isBlank()) {
            throw fehler("admin.pilotanfragen.import.fehler.organisation");
        }
        pruefeLaenge(organisationsName, 150);

        String plz = ersterWert(text(organisation.get("plz")), text(zeile.get("plz")));
        if (!plz.isBlank() && !PLZ_MUSTER.matcher(plz).matches()) {
            throw fehler("admin.pilotanfragen.import.fehler.plz");
        }
        String ort = ersterWert(text(organisation.get("ort")), text(zeile.get("ort")));
        if (ort.isBlank()) {
            throw fehler("admin.pilotanfragen.import.fehler.ort");
        }
        pruefeLaenge(ort, 100);

        PilotAnfrageBereich bereich = rolle == PilotAnfrageRolle.VEREIN
                ? bereich(text(organisation.get("bereich")))
                : null;
        PilotSponsorArt sponsorArt = rolle == PilotAnfrageRolle.SPONSOR
                ? sponsorArt(text(organisation.get("typ")))
                : null;

        String[] name = teileKontaktname(text(zeile.get("kontakt_name")));
        pruefeLaenge(name[0], 80);
        pruefeLaenge(name[1], 80);

        String email = text(zeile.get("email")).strip();
        if (email.isBlank() || !EMAIL_MUSTER.matcher(email).matches()) {
            throw fehler("admin.pilotanfragen.import.fehler.email");
        }
        pruefeLaenge(email, 254);

        Instant eingereichtAm = datum(zeile.get("erstellt_am"));
        Instant einwilligungAm = datum(zeile.get("einwilligung_am"));
        String wortlaut = text(zeile.get("einwilligung_text")).strip();
        if (wortlaut.isBlank()) {
            throw fehler("admin.pilotanfragen.import.fehler.einwilligung");
        }

        String paketname = text(angebot.get("paketname")).strip();
        String gegenleistungen = gegenleistungen(angebot.get("gegenleistungen"));
        String anlass = text(angebot.get("anlass")).strip();
        String interessen = kommasepariert(interesse.get("themen"));
        String zielgruppe = text(interesse.get("suche")).strip();
        String programme = kommasepariert(interesse.get("programme"));
        String funktion = text(kontakt.get("funktion")).strip();
        String telefon = text(kontakt.get("telefon")).strip();
        pruefeLaenge(paketname, 120);
        pruefeLaenge(anlass, 200);
        pruefeLaenge(interessen, 1000);
        pruefeLaenge(zielgruppe, 200);
        pruefeLaenge(programme, 300);
        pruefeLaenge(funktion, 100);
        pruefeLaenge(telefon, 40);

        boolean updates = bool(zeile.get("updates"));
        boolean quellstatusAbweichend = statusAbweichend(zeile.get("status"));
        PilotAnfrage anfrage = new PilotAnfrage(
                rolle,
                organisationsName,
                bereich,
                sponsorArt,
                plz,
                ort,
                name[0],
                name[1],
                email.toLowerCase(Locale.ROOT),
                paketname,
                gegenleistungen,
                null,
                anlass,
                interessen,
                zielgruppe,
                null,
                programme,
                null,
                funktion,
                telefon,
                updates,
                eingereichtAm,
                eingereichtAm);
        Einwilligung einwilligung = new Einwilligung(
                PilotEinwilligungstext.ZWECK, wortlaut, einwilligungAm);
        return new PilotAnfrageImportDatensatz(quellId, anfrage, einwilligung, quellstatusAbweichend);
    }

    private JsonNode daten(JsonNode zeile) {
        JsonNode daten = zeile.get("daten");
        if (daten == null || daten.isNull()) {
            return JsonNodeFactory.instance.objectNode();
        }
        if (daten.isObject()) {
            return daten;
        }
        if (!daten.isTextual() || daten.asText().isBlank()) {
            return JsonNodeFactory.instance.objectNode();
        }
        try {
            JsonNode geparst = objectMapper.readTree(daten.asText().getBytes(StandardCharsets.UTF_8));
            return geparst != null && geparst.isObject()
                    ? geparst
                    : JsonNodeFactory.instance.objectNode();
        } catch (IOException ex) {
            throw fehler("admin.pilotanfragen.import.fehler.daten");
        }
    }

    private String[] teileKontaktname(String kontaktname) {
        String sauber = kontaktname == null ? "" : kontaktname.strip();
        if (sauber.isBlank()) {
            throw fehler("admin.pilotanfragen.import.fehler.kontaktname");
        }
        String[] teile = sauber.split("\\s+");
        if (teile.length == 1) {
            return new String[] {"-", teile[0]};
        }
        String vorname = String.join(" ", java.util.Arrays.copyOf(teile, teile.length - 1));
        return new String[] {vorname, teile[teile.length - 1]};
    }

    private String gegenleistungen(JsonNode gegenleistungen) {
        if (gegenleistungen == null || !gegenleistungen.isArray()) {
            return "";
        }
        List<String> labels = new ArrayList<>();
        for (JsonNode gegenleistung : gegenleistungen) {
            String label = text(gegenleistung.get("label")).strip();
            if (!label.isBlank()) {
                labels.add(label);
            }
        }
        return kuerze(String.join(", ", labels), 1000);
    }

    private String kommasepariert(JsonNode knoten) {
        if (knoten == null || knoten.isNull()) {
            return "";
        }
        if (!knoten.isArray()) {
            return text(knoten).strip();
        }
        List<String> werte = new ArrayList<>();
        for (JsonNode wert : knoten) {
            String eintrag = text(wert).strip();
            if (!eintrag.isBlank()) {
                werte.add(eintrag);
            }
        }
        return String.join(", ", werte);
    }

    private PilotAnfrageRolle rolle(String wert) {
        return switch (wert.strip().toLowerCase(Locale.ROOT)) {
            case "verein" -> PilotAnfrageRolle.VEREIN;
            case "sponsor" -> PilotAnfrageRolle.SPONSOR;
            default -> throw fehler("admin.pilotanfragen.import.fehler.rolle");
        };
    }

    private PilotAnfrageBereich bereich(String wert) {
        if (wert.isBlank()) {
            return null;
        }
        try {
            return PilotAnfrageBereich.valueOf(wert.strip().toUpperCase(Locale.ROOT)
                    .replace(' ', '_').replace('-', '_'));
        } catch (IllegalArgumentException ex) {
            throw fehler("admin.pilotanfragen.import.fehler.bereich");
        }
    }

    private PilotSponsorArt sponsorArt(String wert) {
        if (wert.isBlank()) {
            return null;
        }
        return switch (wert.strip().toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_')) {
            case "agentur" -> PilotSponsorArt.AGENTUR;
            case "partner", "lokaler_partner" -> PilotSponsorArt.LOKALER_PARTNER;
            case "marke" -> PilotSponsorArt.MARKE;
            default -> throw fehler("admin.pilotanfragen.import.fehler.sponsorart");
        };
    }

    private Instant datum(JsonNode knoten) {
        String wert = text(knoten).strip();
        try {
            return LocalDateTime.parse(wert, UTC_DATUM).toInstant(ZoneOffset.UTC);
        } catch (DateTimeException ex) {
            throw fehler("admin.pilotanfragen.import.fehler.datum");
        }
    }

    private boolean bool(JsonNode knoten) {
        if (knoten == null || knoten.isNull() || text(knoten).isBlank()) {
            return false;
        }
        return switch (text(knoten).strip().toLowerCase(Locale.ROOT)) {
            case "1", "true" -> true;
            case "0", "false" -> false;
            default -> throw fehler("admin.pilotanfragen.import.fehler.updates");
        };
    }

    private boolean statusAbweichend(JsonNode knoten) {
        return knoten != null && !knoten.isNull() && !text(knoten).isBlank()
                && !"neu".equalsIgnoreCase(text(knoten).strip());
    }

    private String quellId(JsonNode zeile) {
        String wert = roheQuellId(zeile);
        if (wert.isBlank() || wert.codePoints().anyMatch(Character::isISOControl)) {
            return "—";
        }
        return kuerze(wert, 20);
    }

    private String roheQuellId(JsonNode zeile) {
        return zeile == null ? "" : text(zeile.get("id")).strip();
    }

    private String organisationsName(JsonNode zeile) {
        if (zeile == null || !zeile.isObject()) {
            return "";
        }
        String direkt = text(zeile.get("organisation")).strip();
        JsonNode daten = zeile.get("daten");
        if (daten == null || !daten.isTextual()) {
            JsonNode organisation = objekt(objekt(daten).get("organisation"));
            return ersterWert(text(organisation.get("name")), direkt);
        }
        try {
            JsonNode parsed = objectMapper.readTree(daten.asText());
            JsonNode organisation = objekt(objekt(parsed).get("organisation"));
            return ersterWert(text(organisation.get("name")), direkt);
        } catch (IOException ex) {
            return direkt;
        }
    }

    private JsonNode objekt(JsonNode knoten) {
        return knoten != null && knoten.isObject() ? knoten : JsonNodeFactory.instance.objectNode();
    }

    private String ersterWert(String bevorzugt, String ersatz) {
        return bevorzugt == null || bevorzugt.isBlank() ? ersatz.strip() : bevorzugt.strip();
    }

    private String text(JsonNode knoten) {
        return knoten == null || knoten.isNull() || knoten.isContainerNode() ? "" : knoten.asText("");
    }

    private void pruefeLaenge(String wert, int max) {
        if (wert.codePointCount(0, wert.length()) > max) {
            throw fehler("admin.pilotanfragen.import.fehler.laenge");
        }
    }

    private String kuerze(String wert, int maxCodepoints) {
        int codepoints = wert.codePointCount(0, wert.length());
        return codepoints <= maxCodepoints
                ? wert
                : wert.substring(0, wert.offsetByCodePoints(0, maxCodepoints));
    }

    private ImportZeilenFehler fehler(String meldungsschluessel) {
        return new ImportZeilenFehler(meldungsschluessel);
    }

    private static final class ImportZeilenFehler extends RuntimeException {
        private final String meldungsschluessel;

        private ImportZeilenFehler(String meldungsschluessel) {
            this.meldungsschluessel = meldungsschluessel;
        }
    }
}
