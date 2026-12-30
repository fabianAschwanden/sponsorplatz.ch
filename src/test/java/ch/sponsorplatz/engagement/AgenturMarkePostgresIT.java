package ch.sponsorplatz.engagement;

import ch.sponsorplatz.anfrage.SponsoringAnfrageService;
import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.engagement.application.AgenturMarkeService;
import ch.sponsorplatz.engagement.application.MarkeCockpitAnsicht;
import ch.sponsorplatz.engagement.application.EngagementAbfragen;
import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.lead.application.LeadEingangPort;
import ch.sponsorplatz.lead.application.LeadEingabe;
import ch.sponsorplatz.lead.application.LeadService;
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
import ch.sponsorplatz.projekt.Projekt;
import ch.sponsorplatz.projekt.ProjektRepository;
import ch.sponsorplatz.projekt.Sichtbarkeit;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.projekt.SponsoringPaketRepository;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import ch.sponsorplatz.sponsorart.application.SponsorArtSpeicherPort;
import ch.sponsorplatz.sponsorart.domain.SponsorArt;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles({"prod", "funktionen-an"})
class AgenturMarkePostgresIT {

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "agentur_marke_postgres");
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private AgenturMarkeService agenturMarkeService;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private AppUserRepository benutzer;
    @Autowired private MitgliedschaftService mitgliedschaften;
    @Autowired private ProjektRepository projekte;
    @Autowired private SponsoringPaketRepository pakete;
    @Autowired private SponsoringAnfrageService anfragen;
    @Autowired private GegenleistungPaketAnwendung gegenleistungen;
    @Autowired private EngagementAbfragen engagements;
    @Autowired private LeadEingangPort leadEingang;
    @Autowired private LeadService leads;
    @Autowired private SponsorArtSpeicherPort sponsorArten;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void markeSiehtAgenturwerteNachMarktgebietOhneDoppelzaehlungUndKeinePersonenkontakte()
            throws Exception {
        Organisation marke = neueOrganisation(OrgTyp.UNTERNEHMEN, null);
        Organisation ersteAgentur = neueOrganisation(OrgTyp.UNTERNEHMEN, marke);
        Organisation zweiteAgentur = neueOrganisation(OrgTyp.UNTERNEHMEN, marke);
        Organisation fremdeMarke = neueOrganisation(OrgTyp.UNTERNEHMEN, null);
        String markenMitglied = neuesMitglied(marke, Rolle.ORG_VIEWER);
        String ersterAgenturOwner = neuesMitglied(ersteAgentur, Rolle.ORG_OWNER);
        String zweiterAgenturOwner = neuesMitglied(zweiteAgentur, Rolle.ORG_OWNER);

        UUID erstesGebiet = neuesMarktgebiet("Gebiet A");
        UUID zweitesGebiet = neuesMarktgebiet("Gebiet B");
        sponsorArten.setzeArtAusPilot(marke.getId(), SponsorArt.MARKE);
        sponsorArten.setzeArtAusPilot(fremdeMarke.getId(), SponsorArt.MARKE);
        sponsorArten.speichereProfil(
                ersteAgentur.getId(), SponsorArt.AGENTUR, marke.getId(), Set.of(erstesGebiet, zweitesGebiet));
        sponsorArten.speichereProfil(
                zweiteAgentur.getId(), SponsorArt.AGENTUR, marke.getId(), Set.of(zweitesGebiet));

        UUID erstesEngagement = erstelleEngagement(ersteAgentur, new BigDecimal("100.00"));
        UUID zweitesEngagement = erstelleEngagement(zweiteAgentur, new BigDecimal("50.00"));
        UUID ersteSeite = erstelleVorteilsseite(ersteAgentur, erstesEngagement);
        UUID zweiteSeite = erstelleVorteilsseite(zweiteAgentur, zweitesEngagement);
        erstelleKontakt(ersteAgentur, ersteSeite, LeadStatus.NEU, ersterAgenturOwner);
        erstelleKontakt(ersteAgentur, ersteSeite, LeadStatus.BERATUNG, ersterAgenturOwner);
        erstelleKontakt(ersteAgentur, ersteSeite, LeadStatus.KUNDE, ersterAgenturOwner);
        erstelleKontakt(zweiteAgentur, zweiteSeite, LeadStatus.NEU, zweiterAgenturOwner);
        erstelleKontakt(zweiteAgentur, zweiteSeite, LeadStatus.BERATUNG, zweiterAgenturOwner);

        MarkeCockpitAnsicht cockpit = agenturMarkeService
                .findeMarkenCockpit(marke.getSlug(), markenMitglied, true)
                .orElseThrow();

        assertThat(cockpit.agenturen()).hasSize(2);
        assertThat(cockpit.marktgebiete()).hasSize(2);
        assertThat(cockpit.marktgebiete().get(0).name()).isEqualTo("Gebiet A");
        assertThat(cockpit.marktgebiete().get(0).summe().betragChf()).isEqualByComparingTo("100.00");
        assertThat(cockpit.marktgebiete().get(0).summe().kontakte()).isEqualTo(3);
        assertThat(cockpit.marktgebiete().get(1).name()).isEqualTo("Gebiet B");
        assertThat(cockpit.marktgebiete().get(1).summe().betragChf()).isEqualByComparingTo("150.00");
        assertThat(cockpit.marktgebiete().get(1).summe().kontakte()).isEqualTo(5);
        assertThat(cockpit.summe().betragChf()).isEqualByComparingTo("150.00");
        assertThat(cockpit.summe().engagemente()).isEqualTo(2);
        assertThat(cockpit.summe().kontakte()).isEqualTo(5);
        assertThat(cockpit.summe().beratungen()).isEqualTo(2);
        assertThat(cockpit.summe().kunden()).isEqualTo(1);

        String markenseite = mockMvc.perform(get("/organisationen/" + marke.getSlug() + "/cockpit")
                        .with(user(markenMitglied)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(markenseite)
                .contains("CHF 150.00", "Gebiet A", "Gebiet B")
                .doesNotContain("Beispielvorname", "Beispielnachname", "kontakt@example.test");

        mockMvc.perform(get("/organisationen/" + ersteAgentur.getSlug() + "/kontakte")
                        .with(user(markenMitglied)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/organisationen/" + ersteAgentur.getSlug() + "/agentur")
                        .with(user(markenMitglied)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/organisationen/" + fremdeMarke.getSlug() + "/cockpit")
                        .with(user(markenMitglied)))
                .andExpect(status().isNotFound());
    }

    private UUID neuesMarktgebiet(String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into region (id, code, name) values (?, ?, ?)",
                id, "agentur-marke-" + id, name);
        return id;
    }

    private UUID erstelleEngagement(Organisation sponsor, BigDecimal betrag) {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, null);
        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName("Beispielprojekt Agentur und Marke");
        projekt.setSlug("agentur-marke-projekt-" + UUID.randomUUID());
        projekt.setOrt("Beispielort");
        projekt.setSichtbarkeit(Sichtbarkeit.OEFFENTLICH);
        projekt.setStartDatum(LocalDate.now().minusDays(30));
        projekt.setEndDatum(LocalDate.now().plusDays(30));
        projekt = projekte.saveAndFlush(projekt);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName("Beispielpaket Agentur und Marke");
        paket.setPreisChf(betrag);
        paket = pakete.saveAndFlush(paket);
        gegenleistungen.speichere(paket.getId(), List.of(
                new GegenleistungEingabe("stand", 50, "Beispielgäste", "Ein Anlass")));

        var anfrage = anfragen.erstelle(
                paket, sponsor, verein, "Beispielanfrage", "Beispielkontakt", "kontakt@example.test", null);
        anfragen.annehme(anfrage.getId(), "Beispielzusage");
        return engagements.findeIdsNachAnfragen(List.of(anfrage.getId())).get(anfrage.getId());
    }

    private UUID erstelleVorteilsseite(Organisation sponsor, UUID engagementId) {
        UUID vereinId = jdbc.queryForObject(
                "select verein_org_id from engagement where id = ?", UUID.class, engagementId);
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into vorteilsseite (
                    id, verein_id, partner_id, kurzlink, partnerin_mit_namen, status,
                    freigabe_verein_am, freigabe_partner_am)
                values (?, ?, ?, ?, false, 'FREIGEGEBEN', current_timestamp, current_timestamp)
                """, id, vereinId, sponsor.getId(), id.toString().substring(0, 8));
        return id;
    }

    private void erstelleKontakt(
            Organisation sponsor, UUID seiteId, LeadStatus status, String sponsorOwner) {
        var kontakt = leadEingang.legeKontaktAn(new LeadEingabe(
                sponsor.getId(), LeadQuelle.VORTEILSSEITE, "VORTEILSSEITE", seiteId,
                "Beispielvorname", "Beispielnachname", null, "kontakt@example.test"), true, "Testwortlaut");
        if (status != LeadStatus.NEU) {
            leads.aktualisiereStatus(sponsor.getSlug(), sponsorOwner, kontakt.leadId(), status);
        }
    }

    private String neuesMitglied(Organisation organisation, Rolle rolle) {
        AppUser benutzer = new AppUser();
        benutzer.setEmail(UUID.randomUUID() + "@example.test");
        benutzer.setPasswortHash("test-hash");
        benutzer.setAnzeigename("Beispielmitglied");
        AppUser gespeichert = this.benutzer.saveAndFlush(benutzer);
        mitgliedschaften.fuegeHinzu(organisation.getId(), gespeichert.getId(), rolle, null);
        return gespeichert.getEmail();
    }

    private Organisation neueOrganisation(OrgTyp typ, Organisation eltern) {
        Organisation organisation = new Organisation();
        organisation.setName("Beispielorganisation");
        organisation.setSlug("beispiel-" + UUID.randomUUID());
        organisation.setTyp(typ);
        organisation.setBeispiel(true);
        organisation.setStatus(OrgStatus.ACTIVE);
        organisation.setUebergeordneteOrg(eltern);
        if (typ == OrgTyp.VEREIN) {
            organisation.setBranche(Branche.SPORT);
        } else {
            organisation.setSponsorBranche(SponsorBranche.VERSICHERUNG);
        }
        return organisationen.saveAndFlush(organisation);
    }
}
