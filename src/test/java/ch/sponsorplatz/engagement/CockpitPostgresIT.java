package ch.sponsorplatz.engagement;

import ch.sponsorplatz.anfrage.SponsoringAnfrageService;
import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.engagement.application.EngagementAbfragen;
import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.lead.application.LeadEingabe;
import ch.sponsorplatz.lead.application.LeadService;
import ch.sponsorplatz.lead.application.LeadEingangPort;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles({"prod", "funktionen-an"})
class CockpitPostgresIT {

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "cockpit_postgres");
    }

    @Autowired private MockMvc mockMvc;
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
    @Autowired private JdbcTemplate jdbc;

    @Test
    void zeigtWirkungNachEngagementUndVerweigertFremdemSponsorDenZugriff() throws Exception {
        Organisation mutter = neueOrganisation(OrgTyp.UNTERNEHMEN, null);
        Organisation sponsor = neueOrganisation(OrgTyp.UNTERNEHMEN, mutter);
        Organisation ersterVerein = neueOrganisation(OrgTyp.VEREIN, null);
        Organisation zweiterVerein = neueOrganisation(OrgTyp.VEREIN, null);
        Organisation fremderSponsor = neueOrganisation(OrgTyp.UNTERNEHMEN, null);

        String sponsorOwner = neuesMitglied(sponsor, Rolle.ORG_OWNER);
        String geerbterViewer = neuesMitglied(mutter, Rolle.ORG_VIEWER);
        String fremderOwner = neuesMitglied(fremderSponsor, Rolle.ORG_OWNER);

        UUID erstesEngagement = erstelleEngagement(sponsor, ersterVerein, new BigDecimal("120.00"));
        UUID zweitesEngagement = erstelleEngagement(sponsor, zweiterVerein, new BigDecimal("80.00"));
        UUID fremdesEngagement = erstelleEngagement(
                fremderSponsor, neueOrganisation(OrgTyp.VEREIN, null), new BigDecimal("500.00"));
        jdbc.update("update engagement set betrag_chf = null where id = ?", zweitesEngagement);
        assertThat(fremdesEngagement).isNotEqualTo(erstesEngagement).isNotEqualTo(zweitesEngagement);

        UUID ersteSeite = erstelleVorteilsseite(ersterVerein, sponsor);
        UUID zweiteSeite = erstelleVorteilsseite(zweiterVerein, sponsor);
        erstelleKontakt(sponsor, ersteSeite, LeadStatus.NEU, sponsorOwner);
        erstelleKontakt(sponsor, ersteSeite, LeadStatus.BERATUNG, sponsorOwner);
        erstelleKontakt(sponsor, ersteSeite, LeadStatus.KUNDE, sponsorOwner);
        erstelleKontakt(sponsor, zweiteSeite, LeadStatus.NEU, sponsorOwner);
        erstelleKontakt(sponsor, zweiteSeite, LeadStatus.BERATUNG, sponsorOwner);
        erstelleEmpfehlung(sponsor);

        String pfad = "/organisationen/" + sponsor.getSlug() + "/cockpit";
        String seite = mockMvc.perform(get(pfad).with(user(geerbterViewer)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(seite).contains("Beispielpaket", "Ohne Engagement", "CHF 120.00")
                .contains("Summe der Engagements")
                .doesNotContain("CHF 500.00", "Beispielvorname", "Beispielnachname", "kontakt@example.test");
        assertThat(seite).contains("Cockpit");
        assertThat(seite.substring(seite.indexOf("<table"), seite.indexOf("</table>")))
                .doesNotContain("Vertrag", "Rechnung");
        assertThat(seite).contains(">5<", ">2<", ">1<");

        mockMvc.perform(get(pfad).with(user(fremderOwner)))
                .andExpect(status().isNotFound());
    }

    private UUID erstelleEngagement(Organisation sponsor, Organisation verein, BigDecimal betrag) {
        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName("Beispielprojekt Cockpit");
        projekt.setSlug("cockpit-projekt-" + UUID.randomUUID());
        projekt.setOrt("Beispielort");
        projekt.setSichtbarkeit(Sichtbarkeit.OEFFENTLICH);
        projekt.setStartDatum(LocalDate.now().minusDays(30));
        projekt.setEndDatum(LocalDate.now().plusDays(30));
        projekt = projekte.saveAndFlush(projekt);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName("Beispielpaket");
        paket.setPreisChf(betrag);
        paket = pakete.saveAndFlush(paket);
        gegenleistungen.speichere(paket.getId(), List.of(
                new GegenleistungEingabe("stand", 50, "Beispielgäste", "Ein Anlass")));

        var anfrage = anfragen.erstelle(
                paket, sponsor, verein, "Beispielanfrage", "Beispielkontakt", "kontakt@example.test", null);
        anfragen.annehme(anfrage.getId(), "Beispielzusage");
        return engagements.findeIdsNachAnfragen(List.of(anfrage.getId())).get(anfrage.getId());
    }

    private UUID erstelleVorteilsseite(Organisation verein, Organisation sponsor) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into vorteilsseite (
                    id, verein_id, partner_id, kurzlink, partnerin_mit_namen, status,
                    freigabe_verein_am, freigabe_partner_am)
                values (?, ?, ?, ?, false, 'FREIGEGEBEN', current_timestamp, current_timestamp)
                """, id, verein.getId(), sponsor.getId(), id.toString().substring(0, 8));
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

    private void erstelleEmpfehlung(Organisation sponsor) {
        leadEingang.legeKontaktAn(new LeadEingabe(
                sponsor.getId(), LeadQuelle.EMPFEHLUNG, "EMPFEHLUNG", UUID.randomUUID(),
                "Beispielvorname", "Beispielnachname", null, "kontakt@example.test"), true, "Testwortlaut");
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
