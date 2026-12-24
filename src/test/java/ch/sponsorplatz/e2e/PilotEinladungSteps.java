package ch.sponsorplatz.e2e;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.organisation.SponsorBranche;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Duration;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class PilotEinladungSteps {

    private static final Pattern TOKEN_LINK = Pattern.compile("/pilot\\?einladung=([A-Za-z0-9_-]+)");

    @Autowired private E2EContext ctx;
    @Autowired private E2EFixtures fixtures;
    @Autowired private E2EMailCaptureConfig.CapturingMailVersand mailVersand;
    @Autowired private AppUserRepository benutzer;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private MitgliedschaftService mitgliedschaften;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mockMvc;

    @Wenn("ein geprüfter Sponsor einen Verein einlädt und der Verein die Pilot-Anfrage sendet")
    public void geprüfterSponsorLaedtVereinEinUndPilotAnfrageWirdGesendet() throws Exception {
        mailVersand.leere();
        String email = ctx.eindeutigeEmail("einladung");
        mockMvc.perform(post("/crm/muster-versicherung/einladungen")
                        .with(user(E2EFixtures.SPONSOR_EMAIL))
                        .with(csrf())
                        .param("vereinsName", "Beispielverein aus Einladung")
                        .param("email", email)
                        .param("nachricht", "Willkommen im Pilot"))
                .andExpect(status().is3xxRedirection());

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(mailVersand.nachrichten().stream()
                        .anyMatch(n -> n.empfaenger().equals(email))).isTrue());
        E2EMailCaptureConfig.Nachricht mail = mailVersand.nachrichten().stream()
                .filter(n -> n.empfaenger().equals(email))
                .findFirst()
                .orElseThrow();
        assertThat(mail.inhalt()).contains(E2EFixtures.SPONSOR_NAME, "Beispielverein aus Einladung")
                .doesNotContain(email, "Willkommen im Pilot");
        Matcher matcher = TOKEN_LINK.matcher(mail.inhalt());
        assertThat(matcher.find()).isTrue();
        String token = matcher.group(1);
        ctx.getDaten().put("pilotEinladungEmail", email);
        ctx.getDaten().put("pilotEinladungToken", token);

        String einladungsliste = mockMvc.perform(get("/crm/muster-versicherung/einladungen")
                        .with(user(E2EFixtures.SPONSOR_EMAIL)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(einladungsliste).contains("Beispielverein aus Einladung", "Offen")
                .doesNotContain(email);

        MvcResult landing = mockMvc.perform(get("/pilot").param("einladung", token))
                .andExpect(status().isOk())
                .andReturn();
        String formular = landing.getResponse().getContentAsString();
        assertThat(formular).contains("Beispielverein aus Einladung", E2EFixtures.SPONSOR_NAME, email);
        assertThat(landing.getRequest().getRequestURI()).doesNotContain(email);
        assertThat(landing.getRequest().getParameter("einladung")).isEqualTo(token);
        assertThat(jdbc.queryForObject("select token_hash from pilot_einladung", String.class))
                .hasSize(64).isNotEqualTo(token);

        mockMvc.perform(post("/pilot")
                        .with(csrf())
                        .param("rolle", "VEREIN")
                        .param("organisationsName", "Beispielverein aus Einladung")
                        .param("bereich", "BALLSPORT")
                        .param("plz", "8000")
                        .param("ort", "Beispielort")
                        .param("vorname", "Beispiel")
                        .param("nachname", "Kontakt")
                        .param("email", email)
                        .param("einwilligung", "true")
                        .param("einladungToken", token))
                .andExpect(status().is3xxRedirection());
        UUID anfrageId = jdbc.queryForObject(
                "select id from pilot_anfrage where email = ?", UUID.class, email);
        ctx.getDaten().put("pilotEinladungAnfrageId", anfrageId);
    }

    @Angenommen("ein Sponsor ohne Prüfstatus hat Bearbeitungsrecht")
    public void sponsorOhnePruefstatusMitBearbeitungsrecht() {
        AppUser sponsor = fixtures.appUserRepository().findByEmail(E2EFixtures.SPONSOR_EMAIL).orElseThrow();
        Organisation org = new Organisation();
        org.setName("Ungeprüfter Beispielsponsor");
        org.setSlug("ungepruefter-sponsor-" + UUID.randomUUID());
        org.setTyp(OrgTyp.UNTERNEHMEN);
        org.setSponsorBranche(SponsorBranche.VERSICHERUNG);
        org.setStatus(OrgStatus.PENDING);
        org = organisationen.saveAndFlush(org);
        mitgliedschaften.fuegeHinzu(org.getId(), sponsor.getId(), Rolle.ORG_EDITOR, null);
        ctx.getDaten().put("ungepruefterSponsorSlug", org.getSlug());
    }

    @Wenn("er versucht, einen Verein einzuladen")
    public void ungepruefterSponsorVersuchtEinzuladen() throws Exception {
        MvcResult result = mockMvc.perform(post("/crm/{slug}/einladungen",
                        ctx.<String>daten("ungepruefterSponsorSlug"))
                        .with(user(E2EFixtures.SPONSOR_EMAIL))
                        .with(csrf())
                        .param("vereinsName", "Beispielverein")
                        .param("email", ctx.eindeutigeEmail("gesperrt")))
                .andReturn();
        ctx.getDaten().put("einladungZugriffStatus", result.getResponse().getStatus());
    }

    @Dann("wird der Zugriff mit 403 abgewiesen")
    public void zugriffWirdMit403Abgewiesen() {
        assertThat(ctx.<Integer>daten("einladungZugriffStatus")).isEqualTo(403);
        assertThat(jdbc.queryForObject("select count(*) from pilot_einladung", Integer.class)).isZero();
    }

    @Angenommen("ein geprüfter Sponsor hat eine offene Einladung")
    public void gepruefterSponsorHatOffeneEinladung() throws Exception {
        String email = ctx.eindeutigeEmail("zurueckziehen");
        mockMvc.perform(post("/crm/muster-versicherung/einladungen")
                        .with(user(E2EFixtures.SPONSOR_EMAIL))
                        .with(csrf())
                        .param("vereinsName", "Beispielverein zum Zurückziehen")
                        .param("email", email))
                .andExpect(status().is3xxRedirection());
        UUID sponsorId = organisationen.findBySlug("muster-versicherung").orElseThrow().getId();
        UUID einladungId = jdbc.queryForObject(
                "select id from pilot_einladung where sponsor_organisation_id = ?",
                UUID.class, sponsorId);
        ctx.getDaten().put("pilotEinladungZurueckziehenId", einladungId);
    }

    @Wenn("er die Einladung zurückzieht")
    public void sponsorZiehtEinladungZurueck() throws Exception {
        mockMvc.perform(post("/crm/muster-versicherung/einladungen/{id}/zurueckziehen",
                        ctx.<UUID>daten("pilotEinladungZurueckziehenId"))
                        .with(user(E2EFixtures.SPONSOR_EMAIL))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());
    }

    @Dann("ist die Einladung zurückgezogen und ihre Kontaktadresse gelöscht")
    public void einladungIstZurueckgezogen() {
        UUID einladungId = ctx.daten("pilotEinladungZurueckziehenId");
        assertThat(jdbc.queryForObject(
                "select status from pilot_einladung where id = ?", String.class, einladungId))
                .isEqualTo("ZURUECKGEZOGEN");
        assertThat(jdbc.queryForObject(
                "select email from pilot_einladung where id = ?", String.class, einladungId)).isNull();
        assertThat(jdbc.queryForObject(
                "select token_hash from pilot_einladung where id = ?", String.class, einladungId)).isNull();
    }

    @Angenommen("eine eingeladene Pilot-Anfrage liegt vor")
    public void eingeladenePilotAnfrageLiegtVor() throws Exception {
        geprüfterSponsorLaedtVereinEinUndPilotAnfrageWirdGesendet();
        AppUser admin = new AppUser();
        admin.setEmail("pilot-admin-" + UUID.randomUUID() + "@e2e.test");
        admin.setAnzeigename("Beispiel-Admin");
        admin.setPasswortHash("test-hash");
        admin.setPlatformRolle(PlatformRolle.PLATFORM_ADMIN);
        admin = benutzer.saveAndFlush(admin);
        ctx.getDaten().put("pilotEinladungAdminEmail", admin.getEmail());
    }

    @Wenn("die Verwaltung die Pilot-Anfragen öffnet")
    public void verwaltungOeffnetPilotAnfragen() throws Exception {
        MvcResult result = mockMvc.perform(get("/admin/pilot-anfragen")
                        .with(user(ctx.<String>daten("pilotEinladungAdminEmail")).roles("PLATFORM_ADMIN")))
                .andExpect(status().isOk())
                .andReturn();
        ctx.getDaten().put("pilotEinladungAdminHtml", result.getResponse().getContentAsString());
    }

    @Dann("bleibt die Anfrage ungeprüft und zeigt den einladenden Sponsor")
    public void eingeladeneAnfrageBleibtUngeprueft() {
        String html = ctx.daten("pilotEinladungAdminHtml");
        UUID anfrageId = ctx.daten("pilotEinladungAnfrageId");
        assertThat(html).contains(
                E2EFixtures.SPONSOR_NAME, "Eingeladen von", "/zusage", "/absage");
        assertThat(jdbc.queryForObject(
                "select status from pilot_anfrage where id = ?", String.class, anfrageId)).isEqualTo("NEU");
        assertThat(jdbc.queryForObject(
                "select organisation_id from pilot_anfrage where id = ?", UUID.class, anfrageId)).isNull();
    }

    @Dann("ist die Anfrage mit dem Sponsor verknüpft und die Einladung einmalig verbraucht")
    public void anfrageIstVerknuepftUndEinladungVerbraucht() {
        UUID anfrageId = ctx.daten("pilotEinladungAnfrageId");
        UUID sponsorId = organisationen.findBySlug("muster-versicherung").orElseThrow().getId();
        UUID eingeladenVon = jdbc.queryForObject(
                "select eingeladen_von_sponsor_org_id from pilot_anfrage where id = ?",
                UUID.class, anfrageId);
        assertThat(eingeladenVon).isEqualTo(sponsorId);
        assertThat(jdbc.queryForObject(
                "select status from pilot_anfrage where id = ?", String.class, anfrageId)).isEqualTo("NEU");
        assertThat(jdbc.queryForObject(
                "select status from pilot_einladung", String.class)).isEqualTo("ANGENOMMEN");
        assertThat(jdbc.queryForObject(
                "select email from pilot_einladung", String.class)).isNull();
        assertThat(jdbc.queryForObject(
                "select token_hash from pilot_einladung", String.class)).isNull();
        assertThat(jdbc.queryForObject(
                "select count(*) from einwilligung where bezug_art = 'PILOT_ANFRAGE' and bezug_id = ?",
                Integer.class, anfrageId)).isEqualTo(1);
    }
}
