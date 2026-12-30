package ch.sponsorplatz.lead.adapter.out.persistenz;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.lead.application.LeadAufbewahrungService;
import ch.sponsorplatz.lead.application.LeadEingabe;
import ch.sponsorplatz.lead.application.LeadNichtGefundenException;
import ch.sponsorplatz.lead.application.LeadService;
import ch.sponsorplatz.lead.domain.LeadAufbewahrung;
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
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Clock;
import java.time.Instant;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles({"prod", "funktionen-an"})
class LeadStatusAufbewahrungPostgresIT {

    private static final Instant JETZT = Instant.parse("2026-12-01T10:00:00Z");

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "lead_status_postgres");
    }

    @Autowired private LeadService leads;
    @Autowired private LeadAufbewahrungService aufbewahrung;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private AppUserRepository benutzer;
    @Autowired private MitgliedschaftService mitgliedschaften;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mockMvc;
    @MockitoBean(name = "leadClock") private Clock leadClock;

    private final List<UUID> leadIds = new ArrayList<>();
    private final List<UUID> organisationsIds = new ArrayList<>();
    private final List<UUID> benutzerIds = new ArrayList<>();

    @BeforeEach
    void setzeFesteUhr() {
        when(leadClock.instant()).thenReturn(JETZT);
    }

    @AfterEach
    void bereinigeDaten() {
        for (UUID leadId : leadIds) {
            jdbc.update("delete from audit_log where ziel_id = ?", leadId);
            jdbc.update("delete from lead where id = ?", leadId);
            jdbc.update("delete from einwilligung where bezug_art = 'LEAD' and bezug_id = ?", leadId);
        }
        jdbc.update("delete from audit_log where aktion = 'KONTAKTE_ABGELAUFEN_GELOESCHT'");
        for (UUID organisationId : organisationsIds) {
            jdbc.update("delete from mitgliedschaft where org_id = ?", organisationId);
            jdbc.update("delete from organisation where id = ?", organisationId);
        }
        for (UUID benutzerId : benutzerIds) {
            jdbc.update("delete from app_user where id = ?", benutzerId);
        }
    }

    @Test
    void bearbeitungsrechtIstAufBesitzendeOrganisationBegrenztUndStatusWirdProtokolliert() throws Exception {
        Organisation sponsor = erstelleOrganisation(OrgTyp.UNTERNEHMEN);
        Organisation verein = erstelleOrganisation(OrgTyp.VEREIN);
        String editorEmail = erstelleMitglied(sponsor, Rolle.ORG_EDITOR);
        String viewerEmail = erstelleMitglied(sponsor, Rolle.ORG_VIEWER);
        String vereinEmail = erstelleMitglied(verein, Rolle.ORG_OWNER);
        UUID leadId = erstelleKontakt(sponsor.getId(), verein.getId());
        String pfad = "/organisationen/" + sponsor.getSlug() + "/kontakte/" + leadId + "/status";

        mockMvc.perform(post(pfad)
                        .with(user(editorEmail))
                        .with(csrf())
                        .param("status", LeadStatus.BERATUNG.name()))
                .andExpect(status().is3xxRedirection());

        assertThat(jdbc.queryForObject("select status from lead where id = ?", String.class, leadId))
                .isEqualTo(LeadStatus.BERATUNG.name());
        assertThat(jdbc.queryForObject(
                "select status_geaendert_am from lead where id = ?", Timestamp.class, leadId))
                .isNotNull();
        assertThat(jdbc.queryForObject(
                "select count(*) from audit_log where aktion = 'KONTAKT_STATUS_GEAENDERT' "
                        + "and ziel_id = ? and benutzer_email is null and details is null",
                Integer.class, leadId)).isEqualTo(1);

        String viewerListe = mockMvc.perform(get("/organisationen/" + sponsor.getSlug() + "/kontakte")
                        .with(user(viewerEmail)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(viewerListe).contains("Beratung").doesNotContain("Status speichern");

        mockMvc.perform(post(pfad)
                        .with(user(viewerEmail))
                        .with(csrf())
                        .param("status", LeadStatus.KUNDE.name()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post(pfad)
                        .with(user(vereinEmail))
                        .with(csrf())
                        .param("status", LeadStatus.KUNDE.name()))
                .andExpect(status().isNotFound());
        assertThatThrownBy(() ->
                leads.aktualisiereStatus(sponsor.getSlug(), vereinEmail, leadId, LeadStatus.KUNDE))
                .isInstanceOf(LeadNichtGefundenException.class);
    }

    @Test
    void loeschtNeueUndBearbeiteteKontakteNachDerPassendenAenderungMitEinwilligung() {
        Organisation sponsor = erstelleOrganisation(OrgTyp.UNTERNEHMEN);
        String editorEmail = erstelleMitglied(sponsor, Rolle.ORG_OWNER);
        UUID neuerAbgelaufenerKontakt = erstelleKontakt(sponsor.getId(), UUID.randomUUID());
        UUID neuerAktuellerKontakt = erstelleKontakt(sponsor.getId(), UUID.randomUUID());
        UUID abgelaufenerBeratungsKontakt = erstelleKontakt(sponsor.getId(), UUID.randomUUID());
        UUID abgelaufenerKundenKontakt = erstelleKontakt(sponsor.getId(), UUID.randomUUID());
        UUID aktuellerKundenKontakt = erstelleKontakt(sponsor.getId(), UUID.randomUUID());
        List<UUID> alleKontakte = List.of(
                neuerAbgelaufenerKontakt, neuerAktuellerKontakt, abgelaufenerBeratungsKontakt,
                abgelaufenerKundenKontakt, aktuellerKundenKontakt);
        List<UUID> alleEinwilligungen = alleKontakte.stream().map(this::einwilligungId).toList();

        leads.aktualisiereStatus(
                sponsor.getSlug(), editorEmail, abgelaufenerBeratungsKontakt, LeadStatus.BERATUNG);
        leads.aktualisiereStatus(
                sponsor.getSlug(), editorEmail, abgelaufenerKundenKontakt, LeadStatus.KUNDE);
        leads.aktualisiereStatus(sponsor.getSlug(), editorEmail, aktuellerKundenKontakt, LeadStatus.KUNDE);

        Instant stichtag = LeadAufbewahrung.stichtag(JETZT, Period.ofMonths(12));
        jdbc.update("update lead set erstellt_am = ?, status_geaendert_am = ? where id = ?",
                Timestamp.from(stichtag.minusSeconds(1)), Timestamp.from(stichtag.minusSeconds(1)),
                neuerAbgelaufenerKontakt);
        jdbc.update("update lead set erstellt_am = ?, status_geaendert_am = ? where id = ?",
                Timestamp.from(stichtag.plusSeconds(1)), Timestamp.from(stichtag.plusSeconds(1)),
                neuerAktuellerKontakt);
        for (UUID leadId : List.of(abgelaufenerBeratungsKontakt, abgelaufenerKundenKontakt)) {
            jdbc.update("update lead set erstellt_am = ? where id = ?",
                    Timestamp.from(stichtag.minus(Duration.ofDays(1))), leadId);
            jdbc.update("update lead set status_geaendert_am = ? where id = ?",
                    Timestamp.from(stichtag.minusSeconds(1)), leadId);
        }
        jdbc.update("update lead set erstellt_am = ?, status_geaendert_am = ? where id = ?",
                Timestamp.from(stichtag.minus(Duration.ofDays(1))), Timestamp.from(stichtag.plusSeconds(1)),
                aktuellerKundenKontakt);

        assertThat(aufbewahrung.bereinigeAbgelaufeneKontakte()).isEqualTo(3);
        assertThat(jdbc.queryForObject(
                "select count(*) from lead where id in (?, ?, ?)", Integer.class,
                neuerAbgelaufenerKontakt, abgelaufenerBeratungsKontakt, abgelaufenerKundenKontakt)).isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from einwilligung where id in (?, ?, ?)", Integer.class,
                alleEinwilligungen.get(0), alleEinwilligungen.get(2), alleEinwilligungen.get(3))).isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from lead where id in (?, ?)", Integer.class,
                neuerAktuellerKontakt, aktuellerKundenKontakt)).isEqualTo(2);
        assertThat(jdbc.queryForObject(
                "select count(*) from einwilligung where id in (?, ?)",
                Integer.class, alleEinwilligungen.get(1), alleEinwilligungen.get(4)))
                .isEqualTo(2);

        assertThat(aufbewahrung.bereinigeAbgelaufeneKontakte()).isZero();
        assertThat(jdbc.queryForList(
                "select details from audit_log where aktion = 'KONTAKTE_ABGELAUFEN_GELOESCHT'",
                String.class)).containsExactlyInAnyOrder("0", "3");
        assertThat(jdbc.queryForObject(
                "select count(*) from audit_log where aktion = 'KONTAKTE_ABGELAUFEN_GELOESCHT' "
                        + "and ziel_id is null and benutzer_email is null",
                Integer.class)).isEqualTo(2);
    }

    private Organisation erstelleOrganisation(OrgTyp typ) {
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
        Organisation gespeichert = organisationen.saveAndFlush(organisation);
        organisationsIds.add(gespeichert.getId());
        return gespeichert;
    }

    private String erstelleMitglied(Organisation organisation, Rolle rolle) {
        String email = UUID.randomUUID() + "@example.test";
        AppUser benutzer = new AppUser();
        benutzer.setEmail(email);
        benutzer.setPasswortHash("test-hash");
        benutzer.setAnzeigename("Beispielmitglied");
        AppUser gespeichert = this.benutzer.saveAndFlush(benutzer);
        benutzerIds.add(gespeichert.getId());
        mitgliedschaften.fuegeHinzu(organisation.getId(), gespeichert.getId(), rolle, null);
        return email;
    }

    private UUID erstelleKontakt(UUID besitzendeOrganisationId, UUID vereinsId) {
        var ergebnis = leads.legeKontaktAn(new LeadEingabe(
                besitzendeOrganisationId,
                LeadQuelle.VORTEILSSEITE,
                "VEREIN",
                vereinsId,
                "Beispielvorname",
                "Beispielnachname",
                null,
                "beispiel@example.test"), true, "Testwortlaut");
        leadIds.add(ergebnis.leadId());
        return ergebnis.leadId();
    }

    private UUID einwilligungId(UUID leadId) {
        return jdbc.queryForObject("select einwilligung_id from lead where id = ?", UUID.class, leadId);
    }
}
