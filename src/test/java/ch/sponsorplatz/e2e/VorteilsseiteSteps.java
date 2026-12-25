package ch.sponsorplatz.e2e;

import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteAblage;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteService;
import ch.sponsorplatz.vorteilsseite.application.PartnerbetriebAblagePort;
import ch.sponsorplatz.vorteilsseite.domain.Kurzlink;
import ch.sponsorplatz.vorteilsseite.domain.Partnerbetrieb;
import ch.sponsorplatz.vorteilsseite.domain.Vorteil;
import ch.sponsorplatz.vorteilsseite.domain.VorteilArt;
import ch.sponsorplatz.vorteilsseite.domain.VorteilZielgruppe;
import ch.sponsorplatz.vorteilsseite.domain.Vorteilsseite;
import ch.sponsorplatz.vorteilsseite.domain.VorteilsseiteStatus;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Und;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class VorteilsseiteSteps {

    private static final Pattern FORMULAR = Pattern.compile("<form\\b[^>]*\\bid=\"anfrage\"[^>]*>");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private VorteilsseiteAblage ablage;

    @Autowired
    private PartnerbetriebAblagePort partnerbetriebe;

    @Autowired
    private Clock clock;

    private MvcResult antwort;
    private String vergleichsHtml;
    private String dynamischeSeite;
    private String aktuellerKurzlink;
    private UUID aktuelleSeiteId;

    @Angenommen("ich vergleiche die Beispiel-Vorteilsseiten {string} und {string}")
    public void vorteilsseitenVergleichen(String ersterPfad, String zweiterPfad) throws Exception {
        MvcResult ersteAntwort = mockMvc.perform(get(ersterPfad)).andExpect(status().isOk()).andReturn();
        MvcResult zweiteAntwort = mockMvc.perform(get(zweiterPfad)).andExpect(status().isOk()).andReturn();
        assertThat(ersteAntwort.getResponse().getHeader("X-Robots-Tag")).isEqualTo("noindex, nofollow");
        assertThat(zweiteAntwort.getResponse().getHeader("X-Robots-Tag")).isEqualTo("noindex, nofollow");
        vergleichsHtml = ersteAntwort.getResponse().getContentAsString();
        assertThat(zweiteAntwort.getResponse().getContentAsString()).isEqualTo(vergleichsHtml);
    }

    @Dann("liefern beide Pfade denselben vollständigen Inhalt")
    public void beidePfadeLiefernDieselbeVorlage() {
        assertThat(vergleichsHtml).contains("Beispiel", "name=\"robots\" content=\"noindex, nofollow\"");
    }

    @Angenommen("ich öffne die Beispiel-Vorteilsseite {string}")
    public void vorteilsseiteOeffnen(String pfad) throws Exception {
        antwort = mockMvc.perform(get(pfad)).andExpect(status().isOk()).andReturn();
    }

    @Wenn("ich die Beispiel-Vorteilsseite {string} öffne")
    public void beispielVorteilsseiteOeffnen(String pfad) throws Exception {
        vorteilsseiteOeffnen(pfad);
    }

    @Angenommen("die freigegebene Vorteilsseite des Turnvereins Musterdorf besteht")
    public void musterdorfDemoVorteilsseiteAnlegen() {
        UUID vereinId = UUID.randomUUID();
        UUID partnerId = UUID.randomUUID();
        UUID seiteId = UUID.randomUUID();
        jdbc.update("""
                insert into organisation (id, typ, name, slug, status, branche, beispiel)
                values (?, 'VEREIN', 'Turnverein Musterdorf', ?, 'VERIFIED', 'SPORT', true)
                """, vereinId, "turnverein-musterdorf-" + vereinId);
        jdbc.update("""
                insert into organisation (id, typ, name, slug, status, sponsor_branche, beispiel)
                values (?, 'UNTERNEHMEN', 'Muster Agentur', ?, 'VERIFIED', 'ANDERE', true)
                """, partnerId, "muster-agentur-" + partnerId);
        Instant freigabe = Instant.now(clock);
        List<Vorteil> beispiele = List.of(
                beispielVorteil(seiteId, VorteilArt.RAHMENVERTRAG, "Gemeinsam bewegen", 0),
                beispielVorteil(seiteId, VorteilArt.GUTHABEN_BEITRAG, "Unterstützung für den Vereinsbeitrag", 1),
                beispielVorteil(seiteId, VorteilArt.PARTNERBETRIEBE, "Angebote bei Partnerbetrieben", 2),
                beispielVorteil(seiteId, VorteilArt.AKTION, "Gemeinsam aktiv", 3),
                beispielVorteil(seiteId, VorteilArt.ANLASS, "Begegnung am Turnfest", 4));
        ablage.speichere(new Vorteilsseite(
                seiteId, vereinId, partnerId, new Kurzlink(VorteilsseiteService.BEISPIEL_KURZLINK), false,
                VorteilsseiteStatus.FREIGEGEBEN, freigabe, freigabe,
                "Lies die Hinweise und melde dich beim Verein.", beispiele));
    }

    @Dann("zeigt die Datenbankseite den Turnverein als Beispiel")
    public void datenbankSeiteIstAlsBeispielMarkiert() throws Exception {
        assertThat(html()).contains(
                "Turnverein Musterdorf", "data-weg-waehlen=\"partnerin\"",
                "name=\"robots\" content=\"noindex, nofollow\"");
        assertThat(html().split("class=\"beispiel-badge\"").length - 1).isEqualTo(6);
        assertThat(html()).doesNotContain("Muster Agentur");
    }

    @Dann("ist der Bereich zum Weitergeben geöffnet")
    public void weitergebenBereichIstOffen() throws Exception {
        assertThat(html()).contains("id=\"kit\" open", "Für den Vereinsvorstand");
    }

    @Dann("ist die Beispielseite ohne Anmeldung erreichbar")
    public void seiteIstOeffentlich() {
        assertThat(antwort.getResponse().getStatus()).isEqualTo(200);
        assertThat(antwort.getResponse().getHeader("X-Robots-Tag")).isEqualTo("noindex, nofollow");
    }

    @Und("das Formular übermittelt keine Angaben")
    public void formularUebermitteltKeineAngaben() throws Exception {
        formularHatKeineSpeicherAdresse();
        assertThat(html()).contains("Das Formular übermittelt nichts");
    }

    @Dann("sagt das Formular, dass es nichts übermittelt")
    public void formularHinweisIstSichtbar() throws Exception {
        assertThat(html()).contains("Das Formular übermittelt nichts");
        formularHatKeineSpeicherAdresse();
    }

    @Dann("ist die Beispielseite als Beispiel und noindex gekennzeichnet")
    public void beispielIstNoindex() throws Exception {
        assertThat(html()).contains("Beispiel", "name=\"robots\" content=\"noindex, nofollow\"");
        assertThat(antwort.getResponse().getHeader("X-Robots-Tag")).isEqualTo("noindex, nofollow");
    }

    @Angenommen("eine freigegebene Vorteilsseite mit Kurzlink {string} besteht")
    public void freigegebeneSeiteMitNeutralerPartnerin(String kurzlink) {
        legeVorteilsseiteAn(kurzlink, false);
    }

    @Angenommen("eine freigegebene Vorteilsseite mit benannter Partnerin und Kurzlink {string} besteht")
    public void freigegebeneSeiteMitBenannterPartnerin(String kurzlink) {
        legeVorteilsseiteAn(kurzlink, true);
    }

    @Angenommen("eine freigegebene Vorteilsseite ohne Einlöse-Schritte mit Kurzlink {string} besteht")
    public void freigegebeneSeiteOhneEinloeseSchritte(String kurzlink) {
        legeVorteilsseiteAn(kurzlink, false, null);
    }

    @Wenn("ich die dynamische Vorteilsseite {string} öffne")
    public void dynamischeSeiteOeffnen(String kurzlink) throws Exception {
        aktuellerKurzlink = kurzlink;
        antwort = mockMvc.perform(get("/v/{kurzlink}", kurzlink)).andReturn();
        dynamischeSeite = antwort.getResponse().getContentAsString();
    }

    @Wenn("ich einen Partnerbetrieb mit Link {string} zur Seite hinzufüge")
    public void partnerbetriebHinzufuegen(String link) {
        partnerbetriebe.speichere(new Partnerbetrieb(
                UUID.randomUUID(),
                aktuelleSeiteId,
                "Beispielbetrieb",
                "Beispielort",
                "Ein Vorteil für Mitglieder",
                link,
                null));
    }

    @Dann("zeigt die Seite den Einlöseabschnitt und den unveränderten externen Link")
    public void partnerbetriebUndUnveraenderterLinkWerdenAngezeigt() {
        assertThat(antwort.getResponse().getStatus()).isEqualTo(200);
        assertThat(dynamischeSeite)
                .contains(
                        "Hier löst du deinen Vorteil ein",
                        "Beispielbetrieb",
                        "Beispielort",
                        "Ein Vorteil für Mitglieder",
                        "href=\"https://example.test/angebot?quelle=verein\"",
                        "target=\"_blank\"",
                        "rel=\"noopener noreferrer\"",
                        "Externer Link")
                .doesNotContain("person=", "mitglied=", "tracking=");
    }

    @Dann("ist die Seite ohne Anmeldung noindex und nennt Verein und neutrale Partnerin")
    public void seiteIstOeffentlichMitNeutralerPartnerin() {
        assertThat(antwort.getResponse().getStatus()).isEqualTo(200);
        assertThat(antwort.getResponse().getHeader("X-Robots-Tag")).isEqualTo("noindex, nofollow");
        assertThat(dynamischeSeite).contains(
                "Beispielverein Vorteilsseite", "Versicherungspartnerin",
                "name=\"robots\" content=\"noindex, nofollow\"");
        assertThat(dynamischeSeite).doesNotContain("Muster Partnerin");
    }

    @Dann("nennt die Seite die Partnerin nur nach beiden Freigaben")
    public void partnerinWirdNachFreigabeGenannt() {
        assertThat(dynamischeSeite).contains("Muster Partnerin");
    }

    @Dann("zeigt die Seite Übersicht, Zielgruppe, beide Hinweise und Textkonditionen")
    public void vorteileWerdenAlsTextAngezeigt() {
        assertThat(dynamischeSeite).contains(
                "1", "Vorteil für alle", "Übersicht", "Beispielvorteil",
                "Konditionen nur als Text.", "Für alle", "Hinweis bei der Partnerin", "Hinweis für anderswo");
        assertThat(dynamischeSeite).contains("href=\"#vorteil-");
        assertThat(dynamischeSeite).doesNotContain("/js/vorteilsseite.js");
    }

    @Dann("zeigt die Seite keine abgelaufenen Vorteile")
    public void abgelaufeneVorteileWerdenAusgeblendet() {
        assertThat(dynamischeSeite).contains("Beispielvorteil").doesNotContain("Abgelaufener Vorteil");
    }

    @Dann("zeigt die Vorteilsseite beide Wege und die Einlöse-Schritte aus der Datenbank")
    public void beideWegeUndEinloeseSchritteWerdenAngezeigt() {
        assertThat(dynamischeSeite).contains(
                "Wo bist du versichert?",
                "data-weg-waehlen=\"partnerin\"",
                "data-weg-waehlen=\"anderswo\"",
                "data-weg-hinweis=\"partnerin\"",
                "data-weg-hinweis=\"anderswo\"",
                "Hinweis bei der Partnerin",
                "Hinweis für anderswo",
                "Erster Einlöseschritt",
                "Zweiter Einlöseschritt",
                "Diese Seite prüft deinen Versicherungsstatus nicht. Das macht die Versicherung.",
                "/js/vorteilsseite-weiche.js");
        assertThat(dynamischeSeite).doesNotContain("/js/vorteilsseite.js");
    }

    @Dann("bleibt die Serverantwort mit einer Vorwahl identisch")
    public void serverAntwortMitVorwahlBleibtIdentisch() throws Exception {
        String ohneVorwahl = mockMvc.perform(get("/v/{kurzlink}", aktuellerKurzlink))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String mitVorwahl = mockMvc.perform(get("/v/{kurzlink}", aktuellerKurzlink)
                        .queryParam("kunde", "ja"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(ohneCsrfToken(mitVorwahl)).isEqualTo(ohneCsrfToken(ohneVorwahl));
    }

    private String ohneCsrfToken(String html) {
        return html.replaceAll("name=\"_csrf\" value=\"[^\"]*\"", "name=\"_csrf\" value=\"CSRF\"");
    }

    @Dann("fehlt der Einlösen-Abschnitt ohne gespeicherte Schritte")
    public void einloesenAbschnittOhneSchritteFehlt() {
        assertThat(dynamischeSeite).doesNotContain("id=\"vorteilsseite-einloesen-titel\"");
        assertThat(dynamischeSeite)
                .contains("Diese Seite prüft deinen Versicherungsstatus nicht. Das macht die Versicherung.");
    }

    @Dann("trägt die Seite kein Beispiel-Badge")
    public void echteSeiteHatKeinBeispielBadge() {
        assertThat(dynamischeSeite).doesNotContain("class=\"beispiel-badge\"");
    }

    private void legeVorteilsseiteAn(String kurzlink, boolean partnerinMitNamen) {
        legeVorteilsseiteAn(kurzlink, partnerinMitNamen, "Erster Einlöseschritt\nZweiter Einlöseschritt");
    }

    private void legeVorteilsseiteAn(
            String kurzlink, boolean partnerinMitNamen, String einloesenSchritte) {
        UUID vereinId = UUID.randomUUID();
        UUID partnerId = UUID.randomUUID();
        UUID seiteId = UUID.randomUUID();
        aktuelleSeiteId = seiteId;
        jdbc.update("""
                insert into organisation (id, typ, name, slug, status, branche)
                values (?, 'VEREIN', 'Beispielverein Vorteilsseite', ?, 'VERIFIED', 'SPORT')
                """, vereinId, "vorteilsseite-verein-" + vereinId);
        jdbc.update("""
                insert into organisation (id, typ, name, slug, status, sponsor_branche)
                values (?, 'UNTERNEHMEN', 'Muster Partnerin', ?, 'VERIFIED', 'ANDERE')
                """, partnerId, "vorteilsseite-partner-" + partnerId);
        LocalDate heute = LocalDate.now(clock.withZone(ZoneId.of("Europe/Zurich")));
        List<Vorteil> vorteile = List.of(
                new Vorteil(UUID.randomUUID(), seiteId, VorteilArt.AKTION, "Abgelaufener Vorteil",
                        "Nicht mehr gültig.", VorteilZielgruppe.ALLE,
                        "Alter Hinweis", "Alter Hinweis anderswo", heute.minusDays(1), 0),
                new Vorteil(UUID.randomUUID(), seiteId, VorteilArt.RAHMENVERTRAG, "Beispielvorteil",
                        "Konditionen nur als Text.", VorteilZielgruppe.ALLE,
                        "Hinweis bei der Partnerin", "Hinweis für anderswo", heute.plusDays(1), 1),
                new Vorteil(UUID.randomUUID(), seiteId, VorteilArt.ANLASS, "Vorteil für Versicherte",
                        "Nur für Versicherte der Partnerin.", VorteilZielgruppe.VERSICHERTE,
                        "Versichertenhinweis bei der Partnerin", "Versichertenhinweis anderswo", null, 2));
        Instant freigabe = Instant.now(clock);
        ablage.speichere(new Vorteilsseite(
                seiteId, vereinId, partnerId, new Kurzlink(kurzlink), partnerinMitNamen,
                VorteilsseiteStatus.FREIGEGEBEN, freigabe, freigabe, einloesenSchritte, vorteile));
    }

    private Vorteil beispielVorteil(UUID seiteId, VorteilArt art, String titel, int position) {
        return new Vorteil(UUID.randomUUID(), seiteId, art, titel, "Ein fiktiver Beispieltext.",
                VorteilZielgruppe.ALLE, "Hinweis bei der Partnerin", "Hinweis für anderswo", null, position);
    }

    private void formularHatKeineSpeicherAdresse() throws Exception {
        Matcher formular = FORMULAR.matcher(html());
        assertThat(formular.find()).isTrue();
        assertThat(formular.group()).doesNotContain("action=");
    }

    private String html() throws Exception {
        return antwort.getResponse().getContentAsString();
    }
}
