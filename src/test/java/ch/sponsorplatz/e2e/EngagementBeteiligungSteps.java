package ch.sponsorplatz.e2e;

import ch.sponsorplatz.anfrage.SponsoringAnfrageService;
import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.engagement.application.CockpitAnsicht;
import ch.sponsorplatz.engagement.application.CockpitService;
import ch.sponsorplatz.engagement.application.EngagementAbfragen;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungAblage;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungEingabe;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungGegenleistungEingabe;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungService;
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
import ch.sponsorplatz.sponsorart.application.SponsorArtSpeicherPort;
import ch.sponsorplatz.sponsorart.domain.SponsorArt;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

public class EngagementBeteiligungSteps {

    @Autowired private E2EContext ctx;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private AppUserRepository benutzer;
    @Autowired private MitgliedschaftService mitgliedschaften;
    @Autowired private ProjektRepository projekte;
    @Autowired private SponsoringPaketRepository pakete;
    @Autowired private SponsoringAnfrageService anfragen;
    @Autowired private GegenleistungPaketAnwendung gegenleistungen;
    @Autowired private EngagementAbfragen engagements;
    @Autowired private EngagementBeteiligungAblage beteiligungsAblage;
    @Autowired private EngagementBeteiligungService beteiligungen;
    @Autowired private CockpitService cockpit;
    @Autowired private LeadEingangPort leads;
    @Autowired private SponsorArtSpeicherPort sponsorArten;
    @Autowired private JdbcTemplate jdbc;

    @Angenommen("ein Engagement mit einer offenen Sponsor-Einladung besteht")
    public void engagementMitOffenerEinladung() {
        TestDaten daten = erstelleEngagement();
        UUID beteiligungId = ladeSponsorEin(daten);
        speichere(daten, beteiligungId);
    }

    @Wenn("der eingeladene Sponsor die Einladung annimmt")
    public void eingeladenerSponsorSagtZu() {
        beteiligungen.zusagen(
                ctx.daten("beteiligungEngagementId"),
                ctx.daten("beteiligungId"),
                ctx.daten("beteiligterSponsorId"),
                ctx.daten("beteiligterOwnerEmail"));
    }

    @Dann("ist die Beteiligung mit ihren Gegenleistungen zugesagt")
    public void beteiligungIstZugesagt() {
        var beteiligung = beteiligungsAblage.findeNachId(ctx.daten("beteiligungId")).orElseThrow();
        assertThat(beteiligung.status().name()).isEqualTo("ZUGESAGT");
        assertThat(beteiligung.gegenleistungen()).extracting("typCode").containsExactly("stand");
        assertThat(beteiligung.betragChf()).isEqualByComparingTo("75.00");
    }

    @Angenommen("ein gemeinsames Engagement hat zwei Sponsoren mit eigenen Kontakten")
    public void gemeinsamesEngagementMitKontakten() {
        TestDaten daten = erstelleEngagement();
        UUID beteiligungId = ladeSponsorEin(daten);
        beteiligungen.zusagen(
                daten.engagementId(), beteiligungId, daten.beteiligterSponsor().getId(),
                daten.beteiligterOwnerEmail());
        UUID hauptSponsorSeite = erstelleVorteilsseite(daten.verein(), daten.hauptSponsor());
        Organisation beteiligtenVerein = neueOrganisation(OrgTyp.VEREIN, "zweiter-verein");
        erstelleEngagement(daten.beteiligterSponsor(), beteiligtenVerein);
        UUID beteiligtenSeite = erstelleVorteilsseite(beteiligtenVerein, daten.beteiligterSponsor());
        erstelleKontakte(daten.hauptSponsor(), hauptSponsorSeite, 2);
        erstelleKontakte(daten.beteiligterSponsor(), beteiligtenSeite, 3);
        speichere(daten, beteiligungId);
    }

    @Wenn("beide Sponsoren ihr Cockpit abrufen")
    public void beideSponsorenRufenCockpitAb() {
        TestDaten daten = testDaten();
        CockpitAnsicht haupt = cockpit.findeFuerSponsor(daten.hauptSponsor().getId(), true);
        CockpitAnsicht beteiligt = cockpit.findeFuerSponsor(daten.beteiligterSponsor().getId(), true);
        ctx.getDaten().put("beteiligungHauptCockpit", haupt);
        ctx.getDaten().put("beteiligungWeitererCockpit", beteiligt);
    }

    @Dann("sieht jeder Sponsor nur seine eigenen Kontakte und seinen Betrag")
    public void jederSponsorSiehtNurEigeneKontakte() {
        CockpitAnsicht haupt = ctx.daten("beteiligungHauptCockpit");
        CockpitAnsicht beteiligt = ctx.daten("beteiligungWeitererCockpit");
        assertThat(haupt.summe().betragChf()).isEqualByComparingTo("1250.00");
        assertThat(haupt.summe().kontakte()).isEqualTo(2);
        assertThat(beteiligt.summe().betragChf()).isEqualByComparingTo("75.00");
        assertThat(beteiligt.summe().kontakte()).isEqualTo(3);
    }

    private TestDaten erstelleEngagement() {
        Organisation hauptSponsor = organisationen.findBySlug("muster-versicherung").orElseThrow();
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, "verein");
        Organisation beteiligterSponsor = neueOrganisation(OrgTyp.UNTERNEHMEN, "lokaler-partner");
        sponsorArten.setzeArtAusPilot(beteiligterSponsor.getId(), SponsorArt.LOKALER_PARTNER);
        String vereinsOwner = neuesMitglied(verein, Rolle.ORG_OWNER);
        String beteiligterOwner = neuesMitglied(beteiligterSponsor, Rolle.ORG_OWNER);

        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName("Beispielprojekt Gemeinsames Paket");
        projekt.setSlug("beispielprojekt-gemeinsames-paket-" + UUID.randomUUID());
        projekt.setOrt("Beispielort");
        projekt.setSichtbarkeit(Sichtbarkeit.OEFFENTLICH);
        projekt.setStartDatum(LocalDate.now().minusDays(30));
        projekt.setEndDatum(LocalDate.now().plusDays(30));
        projekt = projekte.saveAndFlush(projekt);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName("Beispielpaket Gemeinsames Paket");
        paket.setPreisChf(new BigDecimal("1250.00"));
        paket = pakete.saveAndFlush(paket);
        gegenleistungen.speichere(paket.getId(), List.of(
                new GegenleistungEingabe("stand", 50, "Beispielgäste", "Ein Anlass")));
        var anfrage = anfragen.erstelle(
                paket, hauptSponsor, verein, "Beispielanfrage", "Beispielkontakt", "kontakt@example.test", null);
        anfragen.annehme(anfrage.getId(), "Beispielzusage");
        UUID engagementId = engagements.findeIdsNachAnfragen(List.of(anfrage.getId())).get(anfrage.getId());
        return new TestDaten(
                engagementId, verein, hauptSponsor, beteiligterSponsor, vereinsOwner, beteiligterOwner);
    }

    private void erstelleEngagement(Organisation sponsor, Organisation verein) {
        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName("Beispielprojekt weiteres Engagement");
        projekt.setSlug("beispielprojekt-weiteres-engagement-" + UUID.randomUUID());
        projekt.setOrt("Beispielort");
        projekt.setSichtbarkeit(Sichtbarkeit.OEFFENTLICH);
        projekt.setStartDatum(LocalDate.now().minusDays(30));
        projekt.setEndDatum(LocalDate.now().plusDays(30));
        projekt = projekte.saveAndFlush(projekt);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName("Beispielpaket weiteres Engagement");
        paket.setPreisChf(BigDecimal.ZERO);
        paket = pakete.saveAndFlush(paket);
        gegenleistungen.speichere(paket.getId(),
                List.of(new GegenleistungEingabe("stand", 50, "Beispielgäste", "Ein Anlass")));
        var anfrage = anfragen.erstelle(
                paket, sponsor, verein, "Beispielanfrage", "Beispielkontakt", "kontakt@example.test", null);
        anfragen.annehme(anfrage.getId(), "Beispielzusage");
    }

    private UUID ladeSponsorEin(TestDaten daten) {
        UUID beteiligungId = beteiligungen.ladeEin(
                daten.engagementId(),
                daten.verein().getId(),
                daten.vereinsOwnerEmail(),
                new EngagementBeteiligungEingabe(
                        daten.beteiligterSponsor().getId(),
                        new BigDecimal("75.00"),
                        List.of(new EngagementBeteiligungGegenleistungEingabe(
                                "stand", 60, "Beispielpublikum", "Ein Anlass"))));
        return beteiligungId;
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

    private void erstelleKontakte(Organisation sponsor, UUID seiteId, int anzahl) {
        for (int i = 0; i < anzahl; i++) {
            leads.legeKontaktAn(new LeadEingabe(
                    sponsor.getId(), LeadQuelle.VORTEILSSEITE, "VORTEILSSEITE", seiteId,
                    "Beispielvorname", "Beispielnachname", null, "kontakt@example.test"), true, "Testwortlaut");
        }
    }

    private String neuesMitglied(Organisation organisation, Rolle rolle) {
        AppUser benutzer = new AppUser();
        benutzer.setEmail(UUID.randomUUID() + "@e2e.test");
        benutzer.setPasswortHash("test-hash");
        benutzer.setAnzeigename("Beispielmitglied");
        AppUser gespeichert = this.benutzer.saveAndFlush(benutzer);
        mitgliedschaften.fuegeHinzu(organisation.getId(), gespeichert.getId(), rolle, null);
        return gespeichert.getEmail();
    }

    private Organisation neueOrganisation(OrgTyp typ, String praefix) {
        Organisation organisation = new Organisation();
        organisation.setName("Beispiel " + praefix);
        organisation.setSlug("beispiel-" + praefix + "-" + UUID.randomUUID());
        organisation.setTyp(typ);
        organisation.setStatus(OrgStatus.ACTIVE);
        organisation.setBeispiel(true);
        if (typ == OrgTyp.VEREIN) {
            organisation.setBranche(Branche.SPORT);
        } else {
            organisation.setSponsorBranche(SponsorBranche.VERSICHERUNG);
        }
        return organisationen.saveAndFlush(organisation);
    }

    private void speichere(TestDaten daten, UUID beteiligungId) {
        ctx.getDaten().put("beteiligungEngagementId", daten.engagementId());
        ctx.getDaten().put("beteiligungId", beteiligungId);
        ctx.getDaten().put("beteiligterSponsorId", daten.beteiligterSponsor().getId());
        ctx.getDaten().put("beteiligterOwnerEmail", daten.beteiligterOwnerEmail());
        ctx.getDaten().put("beteiligungVereinsOwnerEmail", daten.vereinsOwnerEmail());
        ctx.getDaten().put("beteiligungVereinId", daten.verein().getId());
        ctx.getDaten().put("beteiligungHauptSponsorId", daten.hauptSponsor().getId());
    }

    private TestDaten testDaten() {
        return new TestDaten(
                ctx.daten("beteiligungEngagementId"),
                organisationen.findById(ctx.daten("beteiligungVereinId")).orElseThrow(),
                organisationen.findById(ctx.daten("beteiligungHauptSponsorId")).orElseThrow(),
                organisationen.findById(ctx.daten("beteiligterSponsorId")).orElseThrow(),
                ctx.daten("beteiligungVereinsOwnerEmail"),
                ctx.daten("beteiligterOwnerEmail"));
    }

    private record TestDaten(
            UUID engagementId,
            Organisation verein,
            Organisation hauptSponsor,
            Organisation beteiligterSponsor,
            String vereinsOwnerEmail,
            String beteiligterOwnerEmail) {
    }
}
