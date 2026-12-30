package ch.sponsorplatz.e2e;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.lead.application.LeadEingangPort;
import ch.sponsorplatz.lead.application.LeadEingabe;
import ch.sponsorplatz.lead.application.LeadOrganisationPort;
import ch.sponsorplatz.lead.application.LeadService;
import ch.sponsorplatz.lead.application.LeadWiderrufsTokenPort;
import ch.sponsorplatz.lead.application.LeadZugriffVerweigertException;
import ch.sponsorplatz.lead.domain.LeadQuelle;
import ch.sponsorplatz.lead.domain.LeadStatus;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.organisation.SponsorBranche;
import ch.sponsorplatz.shared.config.Formular;
import ch.sponsorplatz.shared.config.FormularDrosselungService;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Und;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class LeadSteps {

    private static final String ORGANISATIONS_SLUG = "muster-versicherung";

    @Autowired private E2EContext ctx;
    @Autowired private LeadEingangPort eingang;
    @Autowired private LeadOrganisationPort organisationen;
    @Autowired private LeadService leads;
    @Autowired private LeadWiderrufsTokenPort tokens;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mockMvc;
    @Autowired private FormularDrosselungService formularDrosselung;
    @Autowired private AppUserRepository benutzer;
    @Autowired private OrganisationRepository organisationenRepo;
    @Autowired private MitgliedschaftService mitgliedschaften;

    @Angenommen("eine geprüfte Sponsororganisation besteht")
    public void organisationBesteht() {
        UUID organisationId = organisationen.findeIdNachSlug(ORGANISATIONS_SLUG).orElseThrow();
        ctx.getDaten().put("leadOrganisationId", organisationId);
        ctx.getDaten().put("leadBezugId", erstelleMitgliedschaft("verein@example.test", OrgTyp.VEREIN));
        erstelleMitgliedschaft("fremd@example.test", OrgTyp.UNTERNEHMEN);
    }

    @Wenn("ein Kontakt mit Einwilligung von der Vorteilsseite erfasst wird")
    public void kontaktErfassen() {
        var ergebnis = eingang.legeKontaktAn(new LeadEingabe(
                ctx.daten("leadOrganisationId"),
                LeadQuelle.VORTEILSSEITE,
                "VEREIN",
                ctx.daten("leadBezugId"),
                "Beispielvorname",
                "Beispielnachname",
                null,
                "kontakt@example.test"), true, "Testwortlaut");
        ctx.getDaten().put("leadId", ergebnis.leadId());
        ctx.getDaten().put("widerrufsToken", ergebnis.widerrufsToken());
    }

    @Dann("ist der Kontakt mit Einwilligungsnachweis und Quelle gespeichert")
    public void kontaktMitEinwilligungIstGespeichert() {
        UUID leadId = ctx.daten("leadId");
        String token = ctx.daten("widerrufsToken");
        assertThat(token).hasSize(43);
        assertThat(jdbc.queryForObject(
                "select widerrufs_token_hash from lead where id = ?", String.class, leadId))
                .isEqualTo(tokens.hashe(token))
                .isNotEqualTo(token);
        assertThat(jdbc.queryForObject(
                "select quelle from lead where id = ?", String.class, leadId))
                .isEqualTo(LeadQuelle.VORTEILSSEITE.name());
        assertThat(jdbc.queryForObject(
                "select besitzende_organisation_id from lead where id = ?", UUID.class, leadId))
                .isEqualTo(ctx.<UUID>daten("leadOrganisationId"));
        assertThat(jdbc.queryForObject(
                "select bezug_id from lead where id = ?", UUID.class, leadId))
                .isEqualTo(ctx.<UUID>daten("leadBezugId"));
        assertThat(jdbc.queryForObject(
                "select count(*) from einwilligung where bezug_art = 'LEAD' and bezug_id = ? "
                        + "and wortlaut = ? and zeitpunkt is not null",
                Integer.class, leadId, "Testwortlaut")).isEqualTo(1);
    }

    @Und("nur ein direktes Mitglied der besitzenden Organisation sieht den Kontakt")
    public void zugriffIstAufMitgliederBeschraenkt() throws Exception {
        assertThat(leads.findeFuerOrganisation(ORGANISATIONS_SLUG, E2EFixtures.SPONSOR_EMAIL))
                .hasSize(1);
        assertThatThrownBy(() -> leads.findeFuerOrganisation(ORGANISATIONS_SLUG, "fremd@example.test"))
                .isInstanceOf(LeadZugriffVerweigertException.class);
        String pfad = "/organisationen/" + ORGANISATIONS_SLUG + "/kontakte";
        mockMvc.perform(get(pfad).with(user(E2EFixtures.SPONSOR_EMAIL)))
                .andExpect(status().isOk());
        mockMvc.perform(get(pfad).with(user("verein@example.test")))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(pfad).with(user("fremd@example.test")))
                .andExpect(status().isNotFound());
    }

    @Dann("kann die besitzende Organisation den Status nachführen und filtern")
    public void statusKannNachgefuehrtUndGefiltertWerden() throws Exception {
        UUID leadId = ctx.daten("leadId");
        String pfad = "/organisationen/" + ORGANISATIONS_SLUG + "/kontakte";
        MvcResult liste = mockMvc.perform(get(pfad).with(user(E2EFixtures.SPONSOR_EMAIL)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(liste.getResponse().getContentAsString())
                .contains("name=\"status\"", "name=\"_csrf\"", "Status speichern");

        mockMvc.perform(post(pfad + "/" + leadId + "/status")
                        .with(user(E2EFixtures.SPONSOR_EMAIL))
                        .with(csrf())
                        .param("status", LeadStatus.BERATUNG.name()))
                .andExpect(status().is3xxRedirection());
        assertThat(jdbc.queryForObject("select status from lead where id = ?", String.class, leadId))
                .isEqualTo(LeadStatus.BERATUNG.name());
        assertThat(jdbc.queryForObject(
                "select status_geaendert_am from lead where id = ?", java.sql.Timestamp.class, leadId))
                .isNotNull();
        assertThat(jdbc.queryForObject(
                "select count(*) from audit_log where aktion = 'KONTAKT_STATUS_GEAENDERT' "
                        + "and ziel_id = ? and benutzer_email is null and details is null",
                Integer.class, leadId)).isEqualTo(1);

        String gefilterteListe = mockMvc.perform(get(pfad)
                        .param("status", LeadStatus.BERATUNG.name())
                        .with(user(E2EFixtures.SPONSOR_EMAIL)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(gefilterteListe).contains("Beispielnachname");
        String ungefilterteListe = mockMvc.perform(get(pfad)
                        .param("status", LeadStatus.NEU.name())
                        .with(user(E2EFixtures.SPONSOR_EMAIL)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(ungefilterteListe).doesNotContain("Beispielnachname");
    }

    @Und("der Verein des Engagements erhält beim Statuswechsel 404")
    public void vereinDesEngagementsErhaelt404() throws Exception {
        mockMvc.perform(post("/organisationen/" + ORGANISATIONS_SLUG + "/kontakte/"
                                + ctx.<UUID>daten("leadId") + "/status")
                        .with(user("verein@example.test"))
                        .with(csrf())
                        .param("status", LeadStatus.KUNDE.name()))
                .andExpect(status().isNotFound());
    }

    @Wenn("ein unbekannter Widerrufs-Token geprüft wird")
    public void unbekanntenTokenPruefen() throws Exception {
        String token = "unbekannter-test-token";
        MvcResult seite = mockMvc.perform(get("/widerruf/{token}", token))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(seite.getResponse().getContentAsString()).doesNotContain("Beispielnachname");
        ctx.getDaten().put("neutraleAntwort", seite.getResponse().getContentAsString());
    }

    @Und("der Widerrufs-Token über die öffentliche Seite verwendet wird")
    public void widerrufsTokenVerwenden() throws Exception {
        MvcResult antwort = mockMvc.perform(post("/widerruf/{token}", ctx.<String>daten("widerrufsToken"))
                        .with(csrf())
                        .with(request -> {
                            request.setRemoteAddr("198.51.100.40");
                            return request;
                        }))
                .andExpect(status().isOk())
                .andReturn();
        ctx.getDaten().put("widerrufsAntwort", antwort.getResponse().getContentAsString());
    }

    @Dann("ein unbekannter Token erhält dieselbe neutrale Antwort")
    public void unbekannterTokenErhaeltNeutraleAntwort() throws Exception {
        MvcResult antwort = mockMvc.perform(post("/widerruf/unbekannter-test-token")
                        .with(csrf())
                        .with(request -> {
                            request.setRemoteAddr("198.51.100.41");
                            return request;
                        }))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(antwort.getResponse().getContentAsString())
                .isEqualTo(ctx.<String>daten("widerrufsAntwort"));
        assertThat(ctx.<String>daten("neutraleAntwort")).contains("Einwilligung widerrufen");
    }

    @Dann("sind Kontakt und Einwilligung gelöscht und der Widerruf ohne Personendaten protokolliert")
    public void kontaktUndEinwilligungSindGeloescht() {
        UUID leadId = ctx.daten("leadId");
        assertThat(jdbc.queryForObject(
                "select count(*) from lead where id = ?", Integer.class, leadId)).isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from einwilligung where bezug_art = 'LEAD' and bezug_id = ?",
                Integer.class, leadId)).isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from audit_log where aktion = 'KONTAKT_WIDERRUFEN' "
                        + "and ziel_id = ? and benutzer_email is null and details is null",
                Integer.class, leadId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select count(*) from audit_log where aktion = 'KONTAKT_WIDERRUFEN' and ziel_id = ?",
                Integer.class, leadId)).isEqualTo(1);
    }

    @Wenn("die Widerrufsseite gedrosselt wird")
    public void widerrufsseiteGedrosseltWird() throws Exception {
        String adresse = "198.51.100.60";
        for (int nummer = 0; nummer < 10; nummer++) {
            assertThat(formularDrosselung.erfasseEingabe(Formular.KONTAKT, adresse)).isTrue();
        }
        MvcResult antwort = mockMvc.perform(post("/widerruf/{token}", ctx.<String>daten("widerrufsToken"))
                        .with(csrf())
                        .with(request -> {
                            request.setRemoteAddr(adresse);
                            return request;
                        }))
                .andReturn();
        ctx.getDaten().put("drosselStatus", antwort.getResponse().getStatus());
    }

    @Dann("wird die Anfrage begrenzt und der Kontakt bleibt bestehen")
    public void anfrageWirdBegrenzt() {
        assertThat(ctx.<Integer>daten("drosselStatus")).isEqualTo(429);
        UUID leadId = ctx.daten("leadId");
        assertThat(jdbc.queryForObject("select count(*) from lead where id = ?", Integer.class, leadId))
                .isEqualTo(1);
    }

    private UUID erstelleMitgliedschaft(String email, OrgTyp typ) {
        AppUser benutzer = new AppUser();
        benutzer.setEmail(email);
        benutzer.setPasswortHash("test-hash");
        benutzer.setAnzeigename("Beispielkontakt");
        AppUser gespeicherterBenutzer = this.benutzer.saveAndFlush(benutzer);

        Organisation organisation = new Organisation();
        organisation.setName("Beispielorganisation");
        organisation.setSlug("beispiel-" + UUID.randomUUID());
        organisation.setTyp(typ);
        organisation.setBeispiel(true);
        organisation.setStatus(OrgStatus.ACTIVE);
        if (typ == OrgTyp.VEREIN) {
            organisation.setBranche(Branche.SPORT);
        } else {
            organisation.setSponsorBranche(SponsorBranche.VERSICHERUNG);
        }
        Organisation gespeicherteOrganisation = organisationenRepo.saveAndFlush(organisation);
        mitgliedschaften.fuegeHinzu(
                gespeicherteOrganisation.getId(), gespeicherterBenutzer.getId(), Rolle.ORG_OWNER, null);
        return gespeicherteOrganisation.getId();
    }
}
