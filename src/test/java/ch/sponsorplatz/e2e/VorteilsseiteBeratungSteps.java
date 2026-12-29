package ch.sponsorplatz.e2e;

import ch.sponsorplatz.lead.domain.LeadQuelle;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.SponsorBranche;
import ch.sponsorplatz.sponsorart.application.SponsorArtSpeicherPort;
import ch.sponsorplatz.sponsorart.domain.SponsorArt;
import ch.sponsorplatz.shared.config.Formular;
import ch.sponsorplatz.shared.config.FormularDrosselungService;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteAblage;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungService;
import ch.sponsorplatz.vorteilsseite.domain.ReichweiteArt;
import ch.sponsorplatz.vorteilsseite.domain.Kurzlink;
import ch.sponsorplatz.vorteilsseite.domain.Vorteilsseite;
import ch.sponsorplatz.vorteilsseite.domain.VorteilsseiteStatus;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Und;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class VorteilsseiteBeratungSteps {

    private static final String KURZLINK = "abc23456";
    private static final String PARTNER_SLUG = "muster-versicherung";
    private static final String IP = "192.0.2.81";
    private static final String VORNAME = "Beispielvorname";
    private static final String NACHNAME = "Beispielnachname";
    private static final String TELEFON = "079 123 45 67";
    private static final String EMAIL = "mitglied@example.test";

    @Autowired private E2EContext ctx;
    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private SponsorArtSpeicherPort sponsorArten;
    @Autowired private VorteilsseiteAblage ablage;
    @Autowired private VorteilsseiteBeratungService beratungsanwendung;
    @Autowired private Clock clock;
    @Autowired private FormularDrosselungService drosselung;
    @Autowired private E2EMailCaptureConfig.CapturingMailVersand mails;

    private UUID seiteId;
    private UUID partnerId;
    private MvcResult antwort;

    @Angenommen("eine freigegebene Beratungsseite besteht")
    public void freigegebeneBeratungsseiteErstellen() {
        mails.leere();
        legeSeiteAn(VorteilsseiteStatus.FREIGEGEBEN);
    }

    @Angenommen("eine Beratungsseite im Entwurf besteht")
    public void entwurfBeratungsseiteErstellen() {
        mails.leere();
        legeSeiteAn(VorteilsseiteStatus.ENTWURF);
    }

    @Angenommen("eine freigegebene Agentur-Beratungsseite besteht")
    public void freigegebeneAgenturBeratungsseiteErstellen() {
        mails.leere();
        Organisation marke = organisationen.findBySlug(PARTNER_SLUG).orElseThrow();
        sponsorArten.setzeArtAusPilot(marke.getId(), SponsorArt.MARKE);
        Organisation agentur = new Organisation();
        agentur.setName("Beispielagentur");
        agentur.setSlug("beispielagentur-" + UUID.randomUUID());
        agentur.setTyp(OrgTyp.UNTERNEHMEN);
        agentur.setSponsorBranche(SponsorBranche.VERSICHERUNG);
        agentur.setStatus(OrgStatus.ACTIVE);
        agentur.setBeispiel(true);
        agentur = organisationen.saveAndFlush(agentur);
        sponsorArten.speichereProfil(agentur.getId(), SponsorArt.AGENTUR, marke.getId(), Set.of());
        legeSeiteAn(VorteilsseiteStatus.FREIGEGEBEN, true, agentur);
    }

    @Angenommen("eine freigegebene Beratungsseite ohne Namensfreigabe besteht")
    public void freigegebeneBeratungsseiteOhneNamensfreigabeErstellen() {
        mails.leere();
        legeSeiteAn(VorteilsseiteStatus.FREIGEGEBEN, false);
    }

    @Wenn("ich eine Beratungsanfrage mit E-Mail absende")
    public void beratungsanfrageMitEmailAbsenden() throws Exception {
        antwort = mockMvc.perform(post("/v/{kurzlink}/beratung", KURZLINK)
                        .with(csrf())
                        .with(adresse(IP))
                        .param("vorname", VORNAME)
                        .param("nachname", NACHNAME)
                        .param("email", EMAIL)
                        .param("telefon", "")
                        .param("einwilligungsKennung", einwilligungsKennung())
                        .param("einwilligung", "true"))
                .andReturn();
    }

    @Wenn("ich das Beratungsformular ohne Kontaktweg und Einwilligung absende")
    public void unvollstaendigeBeratungsanfrageAbsenden() throws Exception {
        antwort = mockMvc.perform(post("/v/{kurzlink}/beratung", KURZLINK)
                        .with(csrf())
                        .with(adresse(IP))
                        .param("vorname", VORNAME)
                        .param("nachname", NACHNAME))
                .andReturn();
    }

    @Wenn("ich das Beratungsformular mit ausgefülltem Honeypot absende")
    public void beratungsformularMitHoneypotAbsenden() throws Exception {
        antwort = mockMvc.perform(post("/v/{kurzlink}/beratung", KURZLINK)
                        .with(csrf())
                        .with(adresse(IP))
                        .param("homepage", "https://spam.example"))
                .andReturn();
    }

    @Wenn("ich eine Beratungsanfrage nur mit Telefon absende")
    public void beratungsanfrageNurMitTelefonAbsenden() throws Exception {
        antwort = mockMvc.perform(post("/v/{kurzlink}/beratung", KURZLINK)
                        .with(csrf())
                        .with(adresse(IP))
                        .param("vorname", VORNAME)
                        .param("nachname", NACHNAME)
                        .param("telefon", TELEFON)
                        .param("email", "")
                        .param("einwilligungsKennung", einwilligungsKennung())
                        .param("einwilligung", "true"))
                .andReturn();
    }

    @Wenn("ich die öffentliche Beratungsseite öffne")
    public void oeffentlicheBeratungsseiteOeffnen() throws Exception {
        antwort = mockMvc.perform(get("/v/{kurzlink}", KURZLINK))
                .andExpect(status().isOk())
                .andReturn();
    }

    @Wenn("sich der Name der Partnerin nach der Anzeige ändert")
    public void partnernameNachAnzeigeAendern() throws Exception {
        MvcResult angezeigteSeite = mockMvc.perform(get("/v/{kurzlink}", KURZLINK))
                .andExpect(status().isOk())
                .andReturn();
        String angezeigteKennung = einwilligungsKennung();
        assertThat(angezeigteSeite.getResponse().getContentAsString()).contains(E2EFixtures.SPONSOR_NAME);

        Organisation partner = organisationen.findById(partnerId).orElseThrow();
        partner.setName("Geänderte O'Connor {Beispiel} <Partner & Co>");
        organisationen.saveAndFlush(partner);

        antwort = mockMvc.perform(post("/v/{kurzlink}/beratung", KURZLINK)
                        .with(csrf())
                        .with(adresse(IP))
                        .param("vorname", VORNAME)
                        .param("nachname", NACHNAME)
                        .param("email", EMAIL)
                        .param("telefon", "")
                        .param("einwilligungsKennung", angezeigteKennung)
                        .param("einwilligung", "true"))
                .andReturn();
    }

    @Dann("wird die Anfrage mit dem neuen Wortlaut und ohne Einwilligung erneut angezeigt")
    public void geaenderteEinwilligungErneutAnzeigen() throws Exception {
        String html = antwort.getResponse().getContentAsString();
        assertThat(antwort.getResponse().getStatus()).isEqualTo(200);
        assertThat(html)
                .contains("Der Empfänger oder Wortlaut hat sich geändert.",
                        "Geänderte O&#39;Connor {Beispiel} &lt;Partner &amp; Co&gt;",
                        "name=\"vorname\" value=\"" + VORNAME + "\"",
                        "name=\"nachname\" value=\"" + NACHNAME + "\"")
                .doesNotContain("checked=\"checked\"", "{0}", "{1}");
        assertThat(jdbc.queryForObject(
                "select count(*) from lead where bezug_id = ?", Integer.class, seiteId)).isZero();
        assertThat(mails.nachrichten()).isEmpty();
    }

    @Dann("wird die Partnerin nur neutral angezeigt")
    public void partnerinNeutralAnzeigen() throws Exception {
        String html = antwort.getResponse().getContentAsString();
        assertThat(html)
                .contains("Versicherungspartnerin")
                .doesNotContain(E2EFixtures.SPONSOR_NAME, "id=\"beratungsformular\"",
                        "einwilligungsWortlaut");
    }

    @Und("die Einwilligung nennt die Agentur statt ihrer Marke")
    public void einwilligungNenntAgenturNichtMarke() {
        String wortlaut = jdbc.queryForObject(
                "select e.wortlaut from einwilligung e join lead l "
                        + "on e.bezug_art = 'LEAD' and e.bezug_id = l.id where l.bezug_id = ?",
                String.class, seiteId);
        assertThat(wortlaut)
                .contains("«Beispielagentur»")
                .doesNotContain(E2EFixtures.SPONSOR_NAME);
    }

    @Und("eine direkte Kontaktanfrage ist nicht verfügbar")
    public void direkteKontaktanfrageNichtVerfuegbar() throws Exception {
        MvcResult postAntwort = mockMvc.perform(post("/v/{kurzlink}/beratung", KURZLINK)
                        .with(csrf())
                        .with(adresse(IP))
                        .param("vorname", VORNAME)
                        .param("nachname", NACHNAME)
                        .param("email", EMAIL)
                        .param("einwilligung", "true"))
                .andReturn();
        assertThat(postAntwort.getResponse().getStatus()).isEqualTo(404);
        assertThat(jdbc.queryForObject(
                "select count(*) from lead where bezug_id = ?", Integer.class, seiteId)).isZero();
        assertThat(mails.nachrichten()).isEmpty();
    }

    @Dann("ist der Kontakt der Partnerorganisation mit Vereinsbezug gespeichert")
    public void kontaktMitEinwilligungIstGespeichert() throws Exception {
        assertThat(antwort.getResponse().getStatus()).isEqualTo(302);
        assertThat(jdbc.queryForObject("select quelle from lead where bezug_id = ?", String.class, seiteId))
                .isEqualTo(LeadQuelle.VORTEILSSEITE.name());
        UUID leadId = jdbc.queryForObject("select id from lead where bezug_id = ?", UUID.class, seiteId);
        assertThat(jdbc.queryForObject(
                "select besitzende_organisation_id from lead where id = ?", UUID.class, leadId))
                .isEqualTo(partnerId);
        assertThat(jdbc.queryForObject(
                "select bezug_art from lead where id = ?", String.class, leadId))
                .isEqualTo("VORTEILSSEITE");
        assertThat(jdbc.queryForObject(
                "select count(*) from einwilligung where bezug_art = 'LEAD' and bezug_id = ? "
                        + "and wortlaut = ? and zeitpunkt is not null",
                Integer.class, leadId,
                beratungsanwendung.findeEinwilligungsAnzeige(KURZLINK, Locale.forLanguageTag("de-CH"))
                        .orElseThrow().wortlaut()))
                .isEqualTo(1);
    }

    @Dann("die Beratungsanfrage ist in der Reichweite gezählt")
    public void beratungsanfrageIstGezahlt() {
        assertThat(jdbc.queryForObject("""
                select anzahl from reichweite_tag
                where vorteilsseite_id = ? and art = ?
                """, Long.class, seiteId, ReichweiteArt.BERATUNGSANFRAGE.name()))
                .isEqualTo(1L);
    }

    @Und("die Agentur erhält eine Benachrichtigung ohne Personendaten")
    public void agenturMailIstDatensparsam() {
        var agenturMail = mails.nachrichten().stream()
                .filter(mail -> mail.empfaenger().equals(E2EFixtures.SPONSOR_EMAIL))
                .findFirst()
                .orElseThrow();
        assertThat(agenturMail.betreff()).contains("Turnverein Beispiel");
        assertThat(agenturMail.inhalt())
                .contains("Turnverein Beispiel", "/organisationen/" + PARTNER_SLUG + "/kontakte")
                .doesNotContain(VORNAME, NACHNAME, TELEFON, EMAIL);
        var bestaetigung = mails.nachrichten().stream()
                .filter(mail -> mail.empfaenger().equals(EMAIL))
                .findFirst()
                .orElseThrow();
        assertThat(bestaetigung.inhalt()).contains("/widerruf/");
        assertThat(jdbc.queryForObject(
                "select count(*) from lead where bezug_id = ?", Integer.class, seiteId)).isEqualTo(1);
    }

    @Dann("sehe ich die Fehler und meine Eingaben bleiben stehen")
    public void validierungsfehlerMitFormdatenAnzeigen() throws Exception {
        String html = antwort.getResponse().getContentAsString();
        assertThat(antwort.getResponse().getStatus()).isEqualTo(200);
        assertThat(html)
                .contains("Beispielvorname", "Beispielnachname",
                        "Gib mindestens eine Telefonnummer oder E-Mail-Adresse an.",
                        "Bitte bestätige die Einwilligung.")
                .contains("role=\"alert\"", "tabindex=\"-1\"", "autofocus",
                        "aria-labelledby=\"beratung-fehler-titel\"",
                        "aria-describedby=\"beratung-kontaktweg-fehler beratung-kontaktweg-hilfe\"",
                        "aria-describedby=\"beratung-einwilligung-fehler beratung-einwilligung-kennung-fehler\"",
                        "id=\"beratung-kontaktweg-fehler\"", "id=\"beratung-einwilligung-fehler\"")
                .doesNotContain("Beratungsanfrage über die Vorteilsseite");
        assertThat(jdbc.queryForObject("select count(*) from lead", Integer.class)).isZero();
    }

    @Dann("wird die Anfrage mit 404 abgelehnt")
    public void entwurfNimmtKeineAnfrageAn() {
        assertThat(antwort.getResponse().getStatus()).isEqualTo(404);
        assertThat(jdbc.queryForObject("select count(*) from lead", Integer.class)).isZero();
    }

    @Dann("enthält das Formular nur Name, Kontaktweg und Einwilligung")
    public void formularFeldlisteIstDatensparsam() throws Exception {
        String html = antwort.getResponse().getContentAsString();
        int start = html.indexOf("id=\"beratungsformular\"");
        int ende = html.indexOf("</form>", start);
        assertThat(start).isGreaterThanOrEqualTo(0);
        String formular = html.substring(start, ende);
        assertThat(formular)
                .contains("name=\"vorname\"", "name=\"nachname\"", "name=\"telefon\"",
                        "name=\"email\"", "name=\"einwilligung\"")
                .doesNotContain("<textarea", "gesundheit", "Gesundheitsangaben");
    }

    @Dann("wird die Anfrage ohne Speicherung still bestätigt")
    public void honeypotWirdStillBestaetigt() {
        assertThat(antwort.getResponse().getStatus()).isEqualTo(302);
        assertThat(antwort.getFlashMap().get(ModelAttributeNames.VORTEILSSEITE_BERATUNG_ERFOLG))
                .isEqualTo(true);
        assertThat(jdbc.queryForObject("select count(*) from lead", Integer.class)).isZero();
        assertThat(mails.nachrichten()).isEmpty();
    }

    @Dann("zeigt die Bestätigungsseite den Widerrufslink einmalig")
    public void widerrufslinkEinmaligAnzeigen() throws Exception {
        assertThat(antwort.getResponse().getStatus()).isEqualTo(302);
        String link = (String) antwort.getFlashMap().get(ModelAttributeNames.WIDERRUFS_LINK);
        java.net.URI widerrufsAdresse = java.net.URI.create(link);
        assertThat(widerrufsAdresse.isAbsolute()).isTrue();
        assertThat(widerrufsAdresse.getPath()).startsWith("/widerruf/");
        MockHttpSession session = (MockHttpSession) antwort.getRequest().getSession(false);
        String ersteAntwort = mockMvc.perform(get("/v/{kurzlink}", KURZLINK).session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String zweiteAntwort = mockMvc.perform(get("/v/{kurzlink}", KURZLINK).session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(ersteAntwort).contains(link);
        assertThat(zweiteAntwort).doesNotContain(link);
        assertThat(mails.nachrichten()).hasSize(1);
    }

    @Dann("sehe ich die Hinweise zu Unverbindlichkeit, Newsletter, Widerruf und Minderjährigen")
    public void beratungshinweiseAnzeigen() throws Exception {
        String html = antwort.getResponse().getContentAsString();
        assertThat(html).contains(
                "Die Anfrage ist unverbindlich.",
                "Du erhältst keinen Newsletter.",
                "Du kannst deine Einwilligung jederzeit widerrufen.",
                "Wenn du unter 18 Jahre alt bist, fragen deine Eltern an.");
    }

    @Angenommen("eine freigegebene Beratungsseite mit eigenem Kurzlink besteht")
    public void rateLimitSeiteErstellen() {
        legeSeiteAn(VorteilsseiteStatus.FREIGEGEBEN);
    }

    @Wenn("die Beratungsanfrage gedrosselt wird")
    public void drosselungAusloesen() throws Exception {
        String adresse = "192.0.2.82";
        for (int i = 0; i < 10; i++) {
            assertThat(drosselung.erfasseEingabe(Formular.BERATUNG, adresse)).isTrue();
        }
        antwort = mockMvc.perform(post("/v/{kurzlink}/beratung", KURZLINK)
                        .with(csrf())
                        .with(adresse(adresse))
                        .param("vorname", VORNAME)
                        .param("nachname", NACHNAME)
                        .param("telefon", TELEFON)
                        .param("einwilligungsKennung", einwilligungsKennung())
                        .param("einwilligung", "true"))
                .andReturn();
    }

    @Dann("wird um einen späteren erneuten Versuch gebeten")
    public void drosselungZeigtNeuenVersuch() throws Exception {
        assertThat(antwort.getResponse().getStatus()).isEqualTo(429);
        assertThat(antwort.getResponse().getContentAsString()).contains("später");
        assertThat(jdbc.queryForObject("select count(*) from lead", Integer.class)).isZero();
    }

    private void legeSeiteAn(VorteilsseiteStatus status) {
        legeSeiteAn(status, status == VorteilsseiteStatus.FREIGEGEBEN);
    }

    private void legeSeiteAn(VorteilsseiteStatus status, boolean partnerinMitNamen) {
        Organisation marke = organisationen.findBySlug(PARTNER_SLUG).orElseThrow();
        sponsorArten.setzeArtAusPilot(marke.getId(), SponsorArt.MARKE);
        legeSeiteAn(status, partnerinMitNamen, marke);
    }

    private void legeSeiteAn(
            VorteilsseiteStatus status, boolean partnerinMitNamen, Organisation partner) {
        partnerId = partner.getId();
        Organisation verein = new Organisation();
        verein.setName("Turnverein Beispiel");
        verein.setSlug("turnverein-beispiel-" + UUID.randomUUID());
        verein.setTyp(OrgTyp.VEREIN);
        verein.setStatus(OrgStatus.VERIFIED);
        verein.setBranche(Branche.SPORT);
        verein.setBeispiel(true);
        UUID vereinId = organisationen.saveAndFlush(verein).getId();
        seiteId = UUID.randomUUID();
        Instant freigabe = status == VorteilsseiteStatus.FREIGEGEBEN ? clock.instant() : null;
        ablage.speichere(new Vorteilsseite(
                seiteId,
                vereinId,
                partnerId,
                new Kurzlink(KURZLINK),
                partnerinMitNamen,
                status,
                freigabe,
                freigabe,
                null,
                java.util.List.of()));
        ctx.getDaten().put("beratungSeiteId", seiteId);
        ctx.getDaten().put("beratungPartnerId", partnerId);
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor adresse(String adresse) {
        return request -> {
            request.setRemoteAddr(adresse);
            return request;
        };
    }

    private String einwilligungsKennung() {
        return beratungsanwendung.findeEinwilligungsAnzeige(
                KURZLINK, Locale.forLanguageTag("de-CH")).map(anzeige -> anzeige.kennung()).orElse("");
    }
}
