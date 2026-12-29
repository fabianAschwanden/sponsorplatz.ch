package ch.sponsorplatz.e2e;

import ch.sponsorplatz.anfrage.SponsoringAnfrageService;
import ch.sponsorplatz.engagement.application.EngagementAbfragen;
import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.lead.application.LeadEingangPort;
import ch.sponsorplatz.lead.application.LeadEingabe;
import ch.sponsorplatz.lead.application.LeadService;
import ch.sponsorplatz.lead.domain.LeadQuelle;
import ch.sponsorplatz.lead.domain.LeadStatus;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.projekt.Projekt;
import ch.sponsorplatz.projekt.ProjektRepository;
import ch.sponsorplatz.projekt.Sichtbarkeit;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.projekt.SponsoringPaketRepository;
import com.microsoft.playwright.Page;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

public class CockpitSteps {

    private static final String PAKET_EINS = "Beispielpaket Cockpit eins";
    private static final String PAKET_ZWEI = "Beispielpaket Cockpit zwei";

    @Autowired private E2EContext ctx;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private ProjektRepository projekte;
    @Autowired private SponsoringPaketRepository pakete;
    @Autowired private SponsoringAnfrageService anfragen;
    @Autowired private GegenleistungPaketAnwendung gegenleistungen;
    @Autowired private EngagementAbfragen engagements;
    @Autowired private LeadEingangPort leadEingang;
    @Autowired private LeadService leads;
    @Autowired private JdbcTemplate jdbc;

    @Angenommen("ein Sponsor hat zwei Engagements und Kontakte mit festen Status")
    @Transactional
    public void sponsorHatEngagementsUndKontakte() {
        Organisation sponsor = organisationen.findBySlug("muster-versicherung").orElseThrow();
        Organisation ersterVerein = neuerVerein("cockpit-eins");
        Organisation zweiterVerein = neuerVerein("cockpit-zwei");

        UUID erstesEngagement = erstelleEngagement(sponsor, ersterVerein, PAKET_EINS, new BigDecimal("120.00"));
        UUID zweitesEngagement = erstelleEngagement(sponsor, zweiterVerein, PAKET_ZWEI, new BigDecimal("80.00"));
        jdbc.update("update engagement set betrag_chf = null where id = ?", zweitesEngagement);

        UUID ersteSeite = erstelleVorteilsseite(ersterVerein, sponsor);
        UUID zweiteSeite = erstelleVorteilsseite(zweiterVerein, sponsor);
        erstelleKontakt(sponsor, ersteSeite, LeadStatus.NEU);
        erstelleKontakt(sponsor, ersteSeite, LeadStatus.BERATUNG);
        erstelleKontakt(sponsor, ersteSeite, LeadStatus.KUNDE);
        erstelleKontakt(sponsor, zweiteSeite, LeadStatus.NEU);
        erstelleKontakt(sponsor, zweiteSeite, LeadStatus.BERATUNG);
        erstelleEmpfehlung(sponsor);
    }

    @Wenn("der Sponsor das Cockpit öffnet")
    public void sponsorOeffnetCockpit() {
        Page page = ctx.getPage();
        page.navigate(ctx.getBaseUrl() + "/login");
        page.locator("#username").fill(E2EFixtures.SPONSOR_EMAIL);
        page.locator("#password").fill(E2EFixtures.SPONSOR_PASSWORT);
        page.locator("button[type=submit]").first().click();
        page.waitForFunction("() => !location.pathname.endsWith('/login')");
        page.navigate(ctx.getBaseUrl() + "/organisationen/muster-versicherung/cockpit");
    }

    @Dann("zeigt das Cockpit die Wirkung je Engagement und zusammengezählt")
    public void cockpitZeigtWirkung() {
        Page page = ctx.getPage();
        List<String> zeilen = page.locator(".cockpit-tabelle tbody tr").allInnerTexts()
                .stream().map(CockpitSteps::normalisiere).toList();
        assertThat(zeilen).anySatisfy(zeile -> assertThat(zeile)
                .contains(PAKET_EINS, "CHF 120.00", "3", "1", "1"));
        assertThat(zeilen).anySatisfy(zeile -> assertThat(zeile)
                .contains(PAKET_ZWEI, "–", "2", "1", "0"));
        assertThat(normalisiere(page.locator(".cockpit-tabelle tfoot tr").innerText()))
                .contains("CHF 120.00", "5", "2", "1");
        assertThat(page.locator(".cockpit-tabelle tfoot tr").innerText())
                .contains("Summe der Engagements");
        assertThat(page.locator(".cockpit-tabelle").innerText())
                .doesNotContain("Vertrag", "Rechnung");
    }

    @Dann("Kontakte ohne Engagement erscheinen separat und ohne Personendaten")
    public void unzugeordneteKontakteSindAnonym() {
        Page page = ctx.getPage();
        String inhalt = page.locator("main").innerText();
        assertThat(inhalt).contains("Ohne Engagement");
        assertThat(inhalt).doesNotContain("Beispielvorname", "Beispielnachname", "kontakt@example.test");
    }

    private UUID erstelleEngagement(
            Organisation sponsor, Organisation verein, String paketName, BigDecimal betrag) {
        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName("Beispielprojekt " + paketName);
        projekt.setSlug("projekt-" + UUID.randomUUID());
        projekt.setOrt("Beispielort");
        projekt.setSichtbarkeit(Sichtbarkeit.OEFFENTLICH);
        projekt.setStartDatum(LocalDate.now().minusDays(30));
        projekt.setEndDatum(LocalDate.now().plusDays(30));
        projekt = projekte.saveAndFlush(projekt);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName(paketName);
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

    private void erstelleKontakt(Organisation sponsor, UUID vorteilsseiteId, LeadStatus status) {
        var kontakt = leadEingang.legeKontaktAn(new LeadEingabe(
                sponsor.getId(), LeadQuelle.VORTEILSSEITE, "VORTEILSSEITE", vorteilsseiteId,
                "Beispielvorname", "Beispielnachname", null, "kontakt@example.test"), true, "Testwortlaut");
        if (status != LeadStatus.NEU) {
            leads.aktualisiereStatus(sponsor.getSlug(), E2EFixtures.SPONSOR_EMAIL, kontakt.leadId(), status);
        }
    }

    private void erstelleEmpfehlung(Organisation sponsor) {
        leadEingang.legeKontaktAn(new LeadEingabe(
                sponsor.getId(), LeadQuelle.EMPFEHLUNG, "EMPFEHLUNG", UUID.randomUUID(),
                "Beispielvorname", "Beispielnachname", null, "kontakt@example.test"), true, "Testwortlaut");
    }

    private Organisation neuerVerein(String suffix) {
        Organisation verein = new Organisation();
        verein.setName("Beispielverein " + suffix);
        verein.setSlug(suffix + "-" + UUID.randomUUID());
        verein.setTyp(OrgTyp.VEREIN);
        verein.setBranche(Branche.SPORT);
        verein.setStatus(OrgStatus.ACTIVE);
        verein.setBeispiel(true);
        return organisationen.saveAndFlush(verein);
    }

    private static String normalisiere(String text) {
        return text.replaceAll("\\s+", " ").trim();
    }
}
