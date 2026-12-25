package ch.sponsorplatz.e2e;

import ch.sponsorplatz.anfrage.SponsoringAnfrageService;
import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.engagement.application.EngagementAbfragen;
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
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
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

public class EngagementSchaufensterSteps {

    private static final String BETRAG = "1234.56";

    @Autowired private E2EContext context;
    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private AppUserRepository benutzer;
    @Autowired private MitgliedschaftService mitgliedschaften;
    @Autowired private ProjektRepository projekte;
    @Autowired private SponsoringPaketRepository pakete;
    @Autowired private SponsoringAnfrageService anfragen;
    @Autowired private GegenleistungPaketAnwendung gegenleistungen;
    @Autowired private EngagementAbfragen engagemente;
    @Autowired private RegionVerwaltung regionen;

    @Angenommen("ein veröffentlichtes Vereinsengagement in Stufe 4 ist noch nicht freigegeben")
    public void bereiteSchaufensterEngagementVor() throws Exception {
        AppUser admin = neuerAdmin();
        RegionView pilot = regionen.alleRegionen(admin.getId()).stream()
                .filter(region -> region.code().equals("pilot"))
                .findFirst()
                .orElseThrow();
        regionen.schalteStufe(pilot.id(), Stufe.UMFELD, true, admin.getId());

        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED, "8000");
        Organisation sponsor = organisationen.findBySlug("muster-versicherung").orElseThrow();
        Organisation partner = neueOrganisation(OrgTyp.UNTERNEHMEN, OrgStatus.VERIFIED, null);
        String ownerEmail = neuesMitglied(verein);
        UUID engagementId = erstelleEngagement(sponsor, verein);
        jdbc.update("update engagement set veroeffentlicht = true where id = ?", engagementId);
        jdbc.update("""
                insert into engagement_beteiligung (
                    id, engagement_id, sponsor_org_id, status, betrag_chf, eingeladen_am, entschieden_am)
                values (?, ?, ?, 'ZUGESAGT', 90.00, current_timestamp, current_timestamp)
                """, UUID.randomUUID(), engagementId, partner.getId());

        context.getDaten().put("schaufensterCode", pilot.code());
        context.getDaten().put("schaufensterEngagementId", engagementId);
        context.getDaten().put("schaufensterVereinSlug", verein.getSlug());
        context.getDaten().put("schaufensterOwnerEmail", ownerEmail);

        String vorher = mockMvc.perform(get("/regionen/{code}/schaufenster", pilot.code()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(vorher).doesNotContain(verein.getName());
    }

    @Wenn("der Verein zustimmt und die drei Texte pflegt")
    public void vereinStimmtZu() throws Exception {
        mockMvc.perform(post("/organisationen/{slug}/engagements/{id}/schaufenster",
                        context.<String>daten("schaufensterVereinSlug"),
                        context.<UUID>daten("schaufensterEngagementId"))
                        .with(user(context.<String>daten("schaufensterOwnerEmail")))
                        .with(csrf())
                        .param("freigegeben", "true")
                        .param("bringtVerein", "Ein sicherer Ort zum Trainieren")
                        .param("bringtSponsor", "Sichtbarkeit in der Region")
                        .param("bringtMitglieder", "Zugang zu neuen Angeboten"))
                .andExpect(status().is3xxRedirection());
    }

    @Dann("zeigt die öffentliche Regionsseite Verein Sponsoren und Dreiklang ohne Beträge")
    public void regionSchaufensterZeigtFreigegebenesEngagement() throws Exception {
        String seite = mockMvc.perform(get(
                        "/regionen/{code}/schaufenster", context.<String>daten("schaufensterCode")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(seite)
                .contains("Muster Versicherung", "Beispielorganisation", "Das bringt es dem Verein",
                        "Ein sicherer Ort zum Trainieren", "Sichtbarkeit in der Region",
                        "Zugang zu neuen Angeboten")
                .doesNotContain(BETRAG, "1'234.56", "CHF 1'234.56");
    }

    private AppUser neuerAdmin() {
        AppUser admin = new AppUser();
        admin.setEmail("schaufenster-admin-" + UUID.randomUUID() + "@example.test");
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
}
