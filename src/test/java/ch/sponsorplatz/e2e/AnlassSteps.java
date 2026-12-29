package ch.sponsorplatz.e2e;

import ch.sponsorplatz.anfrage.SponsoringAnfrageService;
import ch.sponsorplatz.anlass.application.AnlassSeiteView;
import ch.sponsorplatz.anlass.application.AnlassService;
import ch.sponsorplatz.engagement.application.EngagementAbfragen;
import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.lead.domain.LeadQuelle;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.projekt.Event;
import ch.sponsorplatz.projekt.EventService;
import ch.sponsorplatz.projekt.Projekt;
import ch.sponsorplatz.projekt.ProjektRepository;
import ch.sponsorplatz.projekt.Sichtbarkeit;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.projekt.SponsoringPaketRepository;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class AnlassSteps {

    @Autowired private E2EContext ctx;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private EventService events;
    @Autowired private AnlassService anlaesse;
    @Autowired private ProjektRepository projekte;
    @Autowired private SponsoringPaketRepository pakete;
    @Autowired private SponsoringAnfrageService anfragen;
    @Autowired private EngagementAbfragen engagements;
    @Autowired private GegenleistungPaketAnwendung gegenleistungen;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mockMvc;

    private MvcResult seitenAntwort;

    @Angenommen("ein geprüfter Verein veröffentlicht einen Anlass mit Wettbewerb")
    public void anlassMitWettbewerbAnlegen() {
        Organisation verein = neuerVerein();
        Event event = events.erstelle(
                verein.getId(), "Beispielanlass", null, "Beispielort",
                LocalDate.now().plusDays(5), null, null);
        var verwaltung = anlaesse.konfiguriere(
                verein.getId(), verein.getSlug(), event.getId(),
                true, "Beispielangebot am Stand", null, true);
        speichereAnlass(verein, event, verwaltung.kurzlink());
    }

    @Angenommen("ein geprüfter Verein veröffentlicht einen Anlass mit Engagement")
    public void anlassMitEngagementAnlegen() {
        Organisation verein = neuerVerein();
        Organisation sponsor = organisationen.findBySlug("muster-versicherung").orElseThrow();
        Event event = events.erstelle(
                verein.getId(), "Beispielanlass", null, "Beispielort",
                LocalDate.now().plusDays(5), null, null);
        UUID engagementId = erstelleEngagement(sponsor, verein);
        var verwaltung = anlaesse.konfiguriere(
                verein.getId(), verein.getSlug(), event.getId(),
                true, "Beispielangebot am Stand", engagementId, false);
        speichereAnlass(verein, event, verwaltung.kurzlink());
    }

    @Wenn("ich die öffentliche Anlass-Seite öffne")
    public void oeffentlicheAnlassSeiteOeffnen() throws Exception {
        String kurzlink = ctx.daten("anlassKurzlink");
        seitenAntwort = mockMvc.perform(get("/a/{kurzlink}", kurzlink))
                .andExpect(status().isOk())
                .andReturn();
    }

    @Dann("sehe ich Anlassdaten und kann den QR-Code herunterladen")
    public void anlassdatenUndQrCodeSindVerfuegbar() throws Exception {
        assertThat(seitenAntwort.getResponse().getHeader("Set-Cookie")).isNull();
        assertThat(seitenAntwort.getResponse().getContentAsString())
                .contains("Beispielanlass", "Beispielort", "Beispielangebot am Stand");

        byte[] png = mockMvc.perform(get(
                        "/organisationen/{slug}/events/{eventId}/anlass-seite/qr.png",
                        ctx.<String>daten("anlassVereinSlug"), ctx.<UUID>daten("anlassEventId"))
                        .with(user(E2EFixtures.SPONSOR_EMAIL).roles("PLATFORM_ADMIN")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(png).startsWith((byte) 0x89, (byte) 0x50, (byte) 0x4e, (byte) 0x47);
    }

    @Wenn("ich am Anlass-Wettbewerb teilnehme")
    public void amWettbewerbTeilnehmen() throws Exception {
        AnlassSeiteView view = (AnlassSeiteView) seitenAntwort.getModelAndView().getModel()
                .get(ModelAttributeNames.ANLASS_SEITE_VIEW);
        MvcResult antwort = mockMvc.perform(post(
                        "/a/{kurzlink}/teilnahme", ctx.<String>daten("anlassKurzlink"))
                        .param("anlassCsrf", view.teilnahmeCsrfToken())
                        .with(request -> {
                            request.setRemoteAddr("198.51.100.40");
                            return request;
                        }))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(antwort.getResponse().getHeader("Set-Cookie")).isNull();
        ctx.getDaten().put("anlassLosnummer",
                jdbc.queryForObject("select losnummer from event_teilnahme where event_id = ?",
                        String.class, ctx.<UUID>daten("anlassEventId")));
    }

    @Dann("wird genau eine anonyme Losnummer gespeichert und höchstens einmal gezogen")
    public void losnummerWirdAnonymVerarbeitet() throws Exception {
        UUID eventId = ctx.daten("anlassEventId");
        String slug = ctx.daten("anlassVereinSlug");
        assertThat(jdbc.queryForObject(
                "select count(*) from event_teilnahme where event_id = ?", Integer.class, eventId))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select losnummer from event_teilnahme where event_id = ?", String.class, eventId))
                .matches("[0-9]{12}");

        mockMvc.perform(post("/organisationen/{slug}/events/{eventId}/anlass-seite/ziehung",
                        slug, eventId)
                        .with(user(E2EFixtures.SPONSOR_EMAIL).roles("PLATFORM_ADMIN"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(jdbc.queryForObject(
                "select wettbewerb_gewinnnummer from event where id = ?", String.class, eventId))
                .isEqualTo(ctx.<String>daten("anlassLosnummer"));
        mockMvc.perform(post("/organisationen/{slug}/events/{eventId}/anlass-seite/ziehung",
                        slug, eventId)
                        .with(user(E2EFixtures.SPONSOR_EMAIL).roles("PLATFORM_ADMIN"))
                        .with(csrf()))
                .andExpect(status().isConflict());
        assertThat(jdbc.queryForObject(
                "select count(*) from event where id = ? and wettbewerb_gewinnnummer is not null",
                Integer.class, eventId)).isEqualTo(1);
    }

    @Dann("kann ich mit ausdrücklicher Einwilligung Kontakt mit dem Sponsor aufnehmen")
    public void kontaktMitEinwilligungErstellen() throws Exception {
        AnlassSeiteView seite = (AnlassSeiteView) seitenAntwort.getModelAndView().getModel()
                .get(ModelAttributeNames.ANLASS_SEITE_VIEW);
        assertThat(seite.kontaktMoeglich()).isTrue();
        String kurzlink = ctx.daten("anlassKurzlink");
        UUID eventId = ctx.daten("anlassEventId");

        mockMvc.perform(post("/a/{kurzlink}/kontakt", kurzlink)
                        .param("anlassCsrf", seite.kontaktCsrfToken())
                        .param("einwilligungsKennung", seite.einwilligungsKennung())
                        .param("vorname", "Beispiel")
                        .param("nachname", "Mitglied")
                        .param("email", "mitglied@example.test")
                        .param("einwilligung", "false")
                        .with(request -> {
                            request.setRemoteAddr("198.51.100.41");
                            return request;
                        }))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject(
                "select count(*) from lead where bezug_id = ?", Integer.class, eventId)).isZero();

        AnlassSeiteView neu = anlaesse.findeOeffentlicheSeite(
                kurzlink, java.util.Locale.forLanguageTag("de-CH"));
        mockMvc.perform(post("/a/{kurzlink}/kontakt", kurzlink)
                        .param("anlassCsrf", neu.kontaktCsrfToken())
                        .param("einwilligungsKennung", neu.einwilligungsKennung())
                        .param("vorname", "Beispiel")
                        .param("nachname", "Mitglied")
                        .param("email", "mitglied@example.test")
                        .param("einwilligung", "true")
                        .with(request -> {
                            request.setRemoteAddr("198.51.100.42");
                            return request;
                        }))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject(
                "select quelle from lead where bezug_id = ?", String.class, eventId))
                .isEqualTo(LeadQuelle.ANLASS.name());
        assertThat(jdbc.queryForObject(
                "select count(*) from einwilligung where bezug_art = 'LEAD' and bezug_id in "
                        + "(select id from lead where bezug_id = ?)",
                Integer.class, eventId)).isEqualTo(1);
    }

    private Organisation neuerVerein() {
        Organisation verein = new Organisation();
        verein.setName("Beispielverein Anlass");
        verein.setSlug("beispielverein-anlass-" + UUID.randomUUID());
        verein.setTyp(OrgTyp.VEREIN);
        verein.setBranche(Branche.SPORT);
        verein.setStatus(OrgStatus.VERIFIED);
        verein.setBeispiel(true);
        return organisationen.saveAndFlush(verein);
    }

    private UUID erstelleEngagement(Organisation sponsor, Organisation verein) {
        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName("Beispielprojekt Anlass");
        projekt.setSlug("beispielprojekt-anlass-" + UUID.randomUUID());
        projekt.setSichtbarkeit(Sichtbarkeit.OEFFENTLICH);
        projekt = projekte.saveAndFlush(projekt);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName("Beispielpaket Anlass");
        paket.setPreisChf(new BigDecimal("100.00"));
        paket = pakete.saveAndFlush(paket);
        gegenleistungen.speichere(
                paket.getId(),
                List.of(new GegenleistungEingabe("stand", 50, "Beispielgäste", "Einmal pro Saison")));
        var anfrage = anfragen.erstelle(
                paket, sponsor, verein, "Beispielanfrage", "Beispielkontakt",
                "kontakt-" + UUID.randomUUID() + "@e2e.test", null);
        anfragen.annehme(anfrage.getId(), "Beispielzusage");
        UUID engagementId = engagements.findeIdsNachAnfragen(List.of(anfrage.getId())).get(anfrage.getId());
        jdbc.update("update engagement set veroeffentlicht = true where id = ?", engagementId);
        return engagementId;
    }

    private void speichereAnlass(Organisation verein, Event event, String kurzlink) {
        ctx.getDaten().put("anlassEventId", event.getId());
        ctx.getDaten().put("anlassVereinSlug", verein.getSlug());
        ctx.getDaten().put("anlassKurzlink", kurzlink);
    }
}
