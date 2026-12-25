package ch.sponsorplatz.anlass.application;

import ch.sponsorplatz.anfrage.SponsoringAnfrageService;
import ch.sponsorplatz.engagement.application.EngagementAbfragen;
import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.SponsorBranche;
import ch.sponsorplatz.projekt.Event;
import ch.sponsorplatz.projekt.EventService;
import ch.sponsorplatz.projekt.Projekt;
import ch.sponsorplatz.projekt.ProjektRepository;
import ch.sponsorplatz.projekt.Sichtbarkeit;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.projekt.SponsoringPaketRepository;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles({"prod", "funktionen-an"})
class AnlassPostgresIT {

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "anlass_postgres");
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private EventService events;
    @Autowired private AnlassService anlaesse;
    @Autowired private ProjektRepository projekte;
    @Autowired private SponsoringPaketRepository pakete;
    @Autowired private SponsoringAnfrageService anfragen;
    @Autowired private EngagementAbfragen engagemente;
    @Autowired private GegenleistungPaketAnwendung gegenleistungen;

    @Test
    void oeffentlicheSeiteUndTeilnahmeSpeichernKeinePersonendatenOderCookies() throws Exception {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Event event = neuerAnlass(verein);
        var verwaltung = anlaesse.konfiguriere(
                verein.getId(), verein.getSlug(), event.getId(), true, "Beispielangebot", null, true);

        MvcResult seite = mockMvc.perform(get("/a/{kurzlink}", verwaltung.kurzlink()))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(seite.getResponse().getHeader("Set-Cookie")).isNull();
        assertThat(seite.getResponse().getContentAsString())
                .contains("Beispielanlass", "Beispielort", "Beispielangebot");

        AnlassSeiteView view = (AnlassSeiteView) seite.getModelAndView().getModel()
                .get(ModelAttributeNames.ANLASS_SEITE_VIEW);
        MvcResult teilnahme = mockMvc.perform(post("/a/{kurzlink}/teilnahme", verwaltung.kurzlink())
                        .param("anlassCsrf", view.teilnahmeCsrfToken())
                        .with(request -> {
                            request.setRemoteAddr("198.51.100.31");
                            return request;
                        }))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(teilnahme.getResponse().getHeader("Set-Cookie")).isNull();
        assertThat(teilnahme.getResponse().getContentAsString()).containsPattern("[0-9]{12}");
        assertThat(jdbc.queryForObject(
                "select count(*) from event_teilnahme where event_id = ?", Integer.class, event.getId()))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select losnummer from event_teilnahme where event_id = ?", String.class, event.getId()))
                .matches("[0-9]{12}");
        assertThat(jdbc.queryForList("""
                select column_name from information_schema.columns
                 where table_name = 'event_teilnahme' order by ordinal_position
                """, String.class)).containsExactly("event_id", "losnummer", "erstellt_am");

        anlaesse.konfiguriere(
                verein.getId(), verein.getSlug(), event.getId(), false, "Beispielangebot", null, true);
        mockMvc.perform(get("/a/{kurzlink}", verwaltung.kurzlink())).andExpect(status().isNotFound());
        mockMvc.perform(get("/a/{kurzlink}", "unbekannter-kurzlink")).andExpect(status().isNotFound());
    }

    @Test
    void kontaktGehtMitEinwilligungAnSponsorUndFremderVereinErhaelt404() throws Exception {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Organisation sponsor = neueOrganisation(OrgTyp.UNTERNEHMEN, OrgStatus.VERIFIED);
        Organisation fremderVerein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Event event = neuerAnlass(verein);
        UUID engagementId = erstelleEngagement(sponsor, verein);
        var verwaltung = anlaesse.konfiguriere(
                verein.getId(), verein.getSlug(), event.getId(), true, "Beispielangebot", engagementId, false);

        MvcResult seite = mockMvc.perform(get("/a/{kurzlink}", verwaltung.kurzlink()))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(seite.getResponse().getHeader("Set-Cookie")).isNull();
        assertThat(((AnlassSeiteView) seite.getModelAndView().getModel()
                .get(ModelAttributeNames.ANLASS_SEITE_VIEW)).sponsorName()).isEqualTo(sponsor.getName());

        String csrfOhneEinwilligung = ((AnlassSeiteView) seite.getModelAndView().getModel()
                .get(ModelAttributeNames.ANLASS_SEITE_VIEW)).kontaktCsrfToken();
        mockMvc.perform(post("/a/{kurzlink}/kontakt", verwaltung.kurzlink())
                        .param("anlassCsrf", csrfOhneEinwilligung)
                        .param("vorname", "Beispiel")
                        .param("nachname", "Person")
                        .param("email", "kontakt@example.test")
                        .param("einwilligung", "false")
                        .with(request -> {
                            request.setRemoteAddr("198.51.100.32");
                            return request;
                        }))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject(
                "select count(*) from lead where bezug_id = ?", Integer.class, event.getId()))
                .isZero();

        AnlassSeiteView neueSeite = anlaesse.findeOeffentlicheSeite(verwaltung.kurzlink());
        MvcResult kontakt = mockMvc.perform(post("/a/{kurzlink}/kontakt", verwaltung.kurzlink())
                        .param("anlassCsrf", neueSeite.kontaktCsrfToken())
                        .param("vorname", "Beispiel")
                        .param("nachname", "Person")
                        .param("email", "kontakt@example.test")
                        .param("einwilligung", "true")
                        .with(request -> {
                            request.setRemoteAddr("198.51.100.33");
                            return request;
                        }))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(kontakt.getResponse().getHeader("Set-Cookie")).isNull();
        assertThat(jdbc.queryForObject(
                "select besitzende_organisation_id from lead where bezug_id = ?",
                UUID.class, event.getId())).isEqualTo(sponsor.getId());
        assertThat(jdbc.queryForObject(
                "select quelle from lead where bezug_id = ?", String.class, event.getId())).isEqualTo("ANLASS");
        assertThat(jdbc.queryForObject(
                "select count(*) from einwilligung where bezug_art = 'LEAD' and bezug_id in "
                        + "(select id from lead where bezug_id = ?)",
                Integer.class, event.getId())).isEqualTo(1);

        mockMvc.perform(post("/organisationen/{slug}/events/{eventId}/anlass-seite", fremderVerein.getSlug(),
                        event.getId())
                        .with(user("fremd@example.test"))
                        .with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void ungepruefterVereinIstOeffentlichNichtSichtbar() throws Exception {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.PENDING);
        Event event = neuerAnlass(verein);
        var verwaltung = anlaesse.konfiguriere(
                verein.getId(), verein.getSlug(), event.getId(), true, "Beispielangebot", null, false);

        mockMvc.perform(get("/a/{kurzlink}", verwaltung.kurzlink())).andExpect(status().isNotFound());
    }

    private Organisation neueOrganisation(OrgTyp typ, OrgStatus status) {
        Organisation organisation = new Organisation();
        organisation.setName("Beispielorganisation " + UUID.randomUUID());
        organisation.setSlug("beispiel-" + UUID.randomUUID());
        organisation.setTyp(typ);
        organisation.setStatus(status);
        organisation.setBeispiel(true);
        if (typ == OrgTyp.VEREIN) {
            organisation.setBranche(Branche.SPORT);
        } else {
            organisation.setSponsorBranche(SponsorBranche.VERSICHERUNG);
        }
        return organisationen.saveAndFlush(organisation);
    }

    private Event neuerAnlass(Organisation verein) {
        return events.erstelle(
                verein.getId(), "Beispielanlass", null, "Beispielort",
                LocalDate.now().plusDays(5), null, null);
    }

    private UUID erstelleEngagement(Organisation sponsor, Organisation verein) {
        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName("Beispielprojekt " + UUID.randomUUID());
        projekt.setSlug("projekt-" + UUID.randomUUID());
        projekt.setOrt("Beispielort");
        projekt.setSichtbarkeit(Sichtbarkeit.OEFFENTLICH);
        projekt.setStartDatum(LocalDate.now().minusDays(1));
        projekt.setEndDatum(LocalDate.now().plusDays(30));
        projekt = projekte.saveAndFlush(projekt);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName("Beispielpaket");
        paket.setPreisChf(new BigDecimal("100.00"));
        paket = pakete.saveAndFlush(paket);
        gegenleistungen.speichere(
                paket.getId(),
                List.of(new GegenleistungEingabe("stand", 50, "Beispielgäste", "Einmal pro Saison")));

        var anfrage = anfragen.erstelle(
                paket, sponsor, verein, "Beispielanfrage", "Beispielkontakt", "kontakt@example.test", null);
        anfragen.annehme(anfrage.getId(), "Beispielzusage");
        UUID engagementId = engagemente.findeIdsNachAnfragen(List.of(anfrage.getId())).get(anfrage.getId());
        jdbc.update("update engagement set veroeffentlicht = true where id = ?", engagementId);
        return engagementId;
    }
}
