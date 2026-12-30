package ch.sponsorplatz.engagement;

import ch.sponsorplatz.anfrage.SponsoringAnfrageService;
import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungEingabe;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungGegenleistungEingabe;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungService;
import ch.sponsorplatz.engagement.application.EngagementAbfragen;
import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.lead.application.LeadEingangPort;
import ch.sponsorplatz.lead.application.LeadEingabe;
import ch.sponsorplatz.lead.domain.LeadQuelle;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles({"prod", "funktionen-an"})
class EngagementBeteiligungPostgresIT {

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "engagement_bet_postgres");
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
    @Autowired private EngagementBeteiligungService beteiligungen;
    @Autowired private LeadEingangPort leadEingang;
    @Autowired private SponsorArtSpeicherPort sponsorArten;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void beteiligteSponsorenSehenJeweilsNurEigeneKontakteUndBetrag() throws Exception {
        Organisation hauptSponsor = neueOrganisation(OrgTyp.UNTERNEHMEN);
        Organisation beteiligterSponsor = neueOrganisation(OrgTyp.UNTERNEHMEN);
        Organisation fremderSponsor = neueOrganisation(OrgTyp.UNTERNEHMEN);
        Organisation verein = neueOrganisation(OrgTyp.VEREIN);
        sponsorArten.setzeArtAusPilot(hauptSponsor.getId(), SponsorArt.AGENTUR);
        sponsorArten.setzeArtAusPilot(beteiligterSponsor.getId(), SponsorArt.LOKALER_PARTNER);

        String vereinsOwner = neuesMitglied(verein, Rolle.ORG_OWNER);
        String hauptSponsorOwner = neuesMitglied(hauptSponsor, Rolle.ORG_OWNER);
        String beteiligterOwner = neuesMitglied(beteiligterSponsor, Rolle.ORG_OWNER);
        String fremderOwner = neuesMitglied(fremderSponsor, Rolle.ORG_OWNER);

        UUID engagementId = erstelleEngagement(hauptSponsor, verein, new BigDecimal("120.00"));
        UUID beteiligungId = beteiligungen.ladeEin(
                engagementId,
                verein.getId(),
                vereinsOwner,
                new EngagementBeteiligungEingabe(
                        beteiligterSponsor.getId(),
                        new BigDecimal("75.00"),
                        List.of(new EngagementBeteiligungGegenleistungEingabe(
                                "stand", 60, "Beispielpublikum", "Ein Anlass"))));
        beteiligungen.zusagen(engagementId, beteiligungId, beteiligterSponsor.getId(), beteiligterOwner);

        UUID hauptSponsorSeite = erstelleVorteilsseite(verein, hauptSponsor);
        Organisation beteiligtenVerein = neueOrganisation(OrgTyp.VEREIN);
        erstelleEngagement(beteiligterSponsor, beteiligtenVerein, new BigDecimal("90.00"));
        UUID beteiligtenSeite = erstelleVorteilsseite(beteiligtenVerein, beteiligterSponsor);
        erstelleKontakt(hauptSponsor, hauptSponsorSeite);
        erstelleKontakt(hauptSponsor, hauptSponsorSeite);
        erstelleKontakt(beteiligterSponsor, beteiligtenSeite);
        erstelleKontakt(beteiligterSponsor, beteiligtenSeite);
        erstelleKontakt(beteiligterSponsor, beteiligtenSeite);

        String hauptCockpit = mockMvc.perform(get("/organisationen/" + hauptSponsor.getSlug() + "/cockpit")
                        .with(user(hauptSponsorOwner)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(hauptCockpit).contains("CHF 120.00", ">2<")
                .doesNotContain("CHF 75.00", ">3<");

        String beteiligtenCockpit = mockMvc.perform(get(
                        "/organisationen/" + beteiligterSponsor.getSlug() + "/cockpit")
                        .with(user(beteiligterOwner)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(beteiligtenCockpit).contains("CHF 75.00", "CHF 90.00", ">3<")
                .doesNotContain("CHF 120.00");

        String beteiligtenDetail = mockMvc.perform(get(
                        "/organisationen/" + beteiligterSponsor.getSlug()
                                + "/engagements/" + engagementId)
                        .with(user(beteiligterOwner)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(beteiligtenDetail).contains("CHF 75.00")
                .doesNotContain("CHF 120.00");

        mockMvc.perform(get("/organisationen/" + fremderSponsor.getSlug()
                        + "/engagements/" + engagementId)
                        .with(user(fremderOwner)))
                .andExpect(status().isNotFound());
    }

    private UUID erstelleEngagement(Organisation sponsor, Organisation verein, BigDecimal betrag) {
        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName("Beispielprojekt Beteiligung");
        projekt.setSlug("beispielprojekt-beteiligung-" + UUID.randomUUID());
        projekt.setOrt("Beispielort");
        projekt.setSichtbarkeit(Sichtbarkeit.OEFFENTLICH);
        projekt.setStartDatum(LocalDate.now().minusDays(30));
        projekt.setEndDatum(LocalDate.now().plusDays(30));
        projekt = projekte.saveAndFlush(projekt);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName("Beispielpaket Beteiligung");
        paket.setPreisChf(betrag);
        paket = pakete.saveAndFlush(paket);
        gegenleistungen.speichere(paket.getId(), List.of(
                new GegenleistungEingabe("stand", 30, "Beispielgäste", "Ein Anlass")));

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

    private void erstelleKontakt(Organisation sponsor, UUID seiteId) {
        leadEingang.legeKontaktAn(new LeadEingabe(
                sponsor.getId(), LeadQuelle.VORTEILSSEITE, "VORTEILSSEITE", seiteId,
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

    private Organisation neueOrganisation(OrgTyp typ) {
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
        return organisationen.saveAndFlush(organisation);
    }
}
