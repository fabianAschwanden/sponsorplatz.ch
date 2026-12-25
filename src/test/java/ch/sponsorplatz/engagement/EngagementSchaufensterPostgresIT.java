package ch.sponsorplatz.engagement;

import ch.sponsorplatz.anfrage.SponsoringAnfrageService;
import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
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
import ch.sponsorplatz.region.application.RegionVerwaltung;
import ch.sponsorplatz.region.application.RegionView;
import ch.sponsorplatz.region.domain.Stufe;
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
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles({"prod", "funktionen-an"})
class EngagementSchaufensterPostgresIT {

    private static final String BETRAG = "1234.56";

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "engagement_schaufenster");
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private AppUserRepository benutzer;
    @Autowired private MitgliedschaftService mitgliedschaften;
    @Autowired private ProjektRepository projekte;
    @Autowired private SponsoringPaketRepository pakete;
    @Autowired private SponsoringAnfrageService anfragen;
    @Autowired private GegenleistungPaketAnwendung gegenleistungen;
    @Autowired private ch.sponsorplatz.engagement.application.EngagementAbfragen engagemente;
    @Autowired private RegionVerwaltung regionen;

    @Test
    void zustimmungZeigtVeroeffentlichtesEngagementMitDreiklangUndSponsorenOhneBetrag() throws Exception {
        RegionView region = aktivierePilotregion();
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED, "8000");
        Organisation hauptSponsor = neueOrganisation(OrgTyp.UNTERNEHMEN, OrgStatus.VERIFIED, null);
        Organisation weitererSponsor = neueOrganisation(OrgTyp.UNTERNEHMEN, OrgStatus.VERIFIED, null);
        String ownerEmail = neuesMitglied(verein);
        UUID engagementId = erstelleEngagement(hauptSponsor, verein);
        jdbc.update("update engagement set veroeffentlicht = true where id = ?", engagementId);
        fuegeBeteiligtenSponsorHinzu(engagementId, weitererSponsor);

        String vorher = mockMvc.perform(get("/regionen/{code}/schaufenster", region.code()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(vorher).doesNotContain(verein.getName());

        mockMvc.perform(post("/organisationen/{slug}/engagements/{id}/schaufenster",
                        verein.getSlug(), engagementId)
                        .with(user(ownerEmail))
                        .with(csrf())
                        .param("freigegeben", "true")
                        .param("bringtVerein", "Ein sicherer Ort zum Trainieren")
                        .param("bringtSponsor", "Sichtbarkeit in der Region")
                        .param("bringtMitglieder", "Zugang zu neuen Angeboten"))
                .andExpect(status().is3xxRedirection());

        String seite = mockMvc.perform(get("/regionen/{code}/schaufenster", region.code()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(seite)
                .contains(verein.getName(), hauptSponsor.getName(), weitererSponsor.getName())
                .contains("Ein sicherer Ort zum Trainieren", "Sichtbarkeit in der Region",
                        "Zugang zu neuen Angeboten")
                .doesNotContain(BETRAG, "1'234.56", "CHF 1'234.56");
    }

    @Test
    void ungepruefterVereinUndNichtZugestimmtesEngagementBleibenUnsichtbar() throws Exception {
        RegionView region = aktivierePilotregion();
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED, "8000");
        Organisation sponsor = neueOrganisation(OrgTyp.UNTERNEHMEN, OrgStatus.VERIFIED, null);
        UUID engagementId = erstelleEngagement(sponsor, verein);
        verein.setStatus(OrgStatus.PENDING);
        organisationen.saveAndFlush(verein);
        jdbc.update("""
                update engagement
                   set veroeffentlicht = true,
                       schaufenster_freigegeben = true,
                       schaufenster_bringt_verein = 'Beispieltext'
                 where id = ?
                """, engagementId);

        String seite = mockMvc.perform(get("/regionen/{code}/schaufenster", region.code()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(seite).doesNotContain(verein.getName(), "Beispieltext");
    }

    @Test
    void regionOhneStufeVierAntwortetMit404() throws Exception {
        AppUser admin = neuerAdmin();
        String code = "stufe3-" + UUID.randomUUID().toString().substring(0, 8);
        UUID regionId = regionen.legeRegionAn(code, "Beispielregion", admin.getId());
        regionen.schalteStufe(regionId, Stufe.WIRKUNG, true, admin.getId());

        mockMvc.perform(get("/regionen/{code}/schaufenster", code))
                .andExpect(status().isNotFound());
    }

    private RegionView aktivierePilotregion() {
        AppUser admin = neuerAdmin();
        RegionView pilot = regionen.alleRegionen(admin.getId()).stream()
                .filter(region -> region.code().equals("pilot"))
                .findFirst()
                .orElseThrow();
        if (!pilot.freigeschalteteStufen().contains(Stufe.UMFELD)) {
            regionen.schalteStufe(pilot.id(), Stufe.UMFELD, true, admin.getId());
        }
        return pilot;
    }

    private AppUser neuerAdmin() {
        AppUser admin = new AppUser();
        admin.setEmail("region-admin-" + UUID.randomUUID() + "@example.test");
        admin.setPasswortHash("test-hash");
        admin.setAnzeigename("Beispiel Admin");
        admin.setPlatformRolle(PlatformRolle.PLATFORM_ADMIN);
        admin.setEmailVerifiziert(true);
        return benutzer.saveAndFlush(admin);
    }

    private Organisation neueOrganisation(OrgTyp typ, OrgStatus status, String plz) {
        Organisation organisation = new Organisation();
        organisation.setName("Beispielorganisation " + UUID.randomUUID());
        organisation.setSlug("beispiel-" + UUID.randomUUID());
        organisation.setTyp(typ);
        organisation.setStatus(status);
        organisation.setBeispiel(true);
        organisation.setPostleitzahl(plz);
        if (typ == OrgTyp.VEREIN) {
            organisation.setBranche(Branche.SPORT);
        } else {
            organisation.setSponsorBranche(SponsorBranche.VERSICHERUNG);
        }
        return organisationen.saveAndFlush(organisation);
    }

    private String neuesMitglied(Organisation verein) {
        AppUser user = new AppUser();
        user.setEmail("verein-" + UUID.randomUUID() + "@example.test");
        user.setPasswortHash("test-hash");
        user.setAnzeigename("Beispielmitglied");
        AppUser gespeichert = benutzer.saveAndFlush(user);
        mitgliedschaften.fuegeHinzu(verein.getId(), gespeichert.getId(), Rolle.ORG_OWNER, null);
        return gespeichert.getEmail();
    }

    private UUID erstelleEngagement(Organisation sponsor, Organisation verein) {
        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName("Beispielprojekt Schaufenster");
        projekt.setSlug("projekt-" + UUID.randomUUID());
        projekt.setOrt("Beispielort");
        projekt.setSichtbarkeit(Sichtbarkeit.OEFFENTLICH);
        projekt.setStartDatum(LocalDate.now().minusDays(1));
        projekt.setEndDatum(LocalDate.now().plusDays(30));
        projekt = projekte.saveAndFlush(projekt);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName("Beispielpaket");
        paket.setPreisChf(new BigDecimal(BETRAG));
        paket = pakete.saveAndFlush(paket);
        gegenleistungen.speichere(
                paket.getId(), List.of(new GegenleistungEingabe("stand", 50, "Beispielgäste", "Ein Anlass")));

        var anfrage = anfragen.erstelle(
                paket, sponsor, verein, "Beispielanfrage", "Beispielkontakt", "kontakt@example.test", null);
        anfragen.annehme(anfrage.getId(), "Beispielzusage");
        return engagemente.findeIdsNachAnfragen(List.of(anfrage.getId())).get(anfrage.getId());
    }

    private void fuegeBeteiligtenSponsorHinzu(UUID engagementId, Organisation sponsor) {
        jdbc.update("""
                insert into engagement_beteiligung (
                    id, engagement_id, sponsor_org_id, status, betrag_chf, eingeladen_am, entschieden_am)
                values (?, ?, ?, 'ZUGESAGT', 90.00, current_timestamp, current_timestamp)
                """, UUID.randomUUID(), engagementId, sponsor.getId());
    }
}
