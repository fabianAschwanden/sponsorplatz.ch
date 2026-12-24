package ch.sponsorplatz.e2e;

import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteAblage;
import ch.sponsorplatz.vorteilsseite.domain.Kurzlink;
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
    private Clock clock;

    private MvcResult antwort;
    private String vergleichsHtml;
    private String dynamischeSeite;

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

    @Wenn("ich die dynamische Vorteilsseite {string} öffne")
    public void dynamischeSeiteOeffnen(String kurzlink) throws Exception {
        antwort = mockMvc.perform(get("/v/{kurzlink}", kurzlink)).andReturn();
        dynamischeSeite = antwort.getResponse().getContentAsString();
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

    private void legeVorteilsseiteAn(String kurzlink, boolean partnerinMitNamen) {
        UUID vereinId = UUID.randomUUID();
        UUID partnerId = UUID.randomUUID();
        UUID seiteId = UUID.randomUUID();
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
                        "Hinweis bei der Partnerin", "Hinweis für anderswo", heute.plusDays(1), 1));
        Instant freigabe = Instant.now(clock);
        ablage.speichere(new Vorteilsseite(
                seiteId, vereinId, partnerId, new Kurzlink(kurzlink), partnerinMitNamen,
                VorteilsseiteStatus.FREIGEGEBEN, freigabe, freigabe, "Einlösen in Schritten", vorteile));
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
