package ch.sponsorplatz.e2e;

import ch.sponsorplatz.anfrage.AnfrageView;
import ch.sponsorplatz.anfrage.SponsoringAnfrageService;
import ch.sponsorplatz.engagement.application.EngagementAbfragen;
import ch.sponsorplatz.engagement.application.EngagementAnsicht;
import ch.sponsorplatz.engagement.application.EngagementBeispielVeroeffentlichen;
import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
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
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

public class EngagementSteps {

    @Autowired private E2EContext ctx;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private ProjektRepository projekte;
    @Autowired private SponsoringPaketRepository pakete;
    @Autowired private SponsoringAnfrageService anfragen;
    @Autowired private GegenleistungPaketAnwendung gegenleistungen;
    @Autowired private EngagementAbfragen engagements;
    @Autowired private EngagementBeispielVeroeffentlichen engagementBeispielVeroeffentlichen;

    @Angenommen("eine neue Paket-Anfrage mit Gegenleistungen vorliegt")
    @Transactional
    public void paketAnfrageMitGegenleistungenErstellen() {
        Organisation sponsor = organisationen.findBySlug("muster-versicherung").orElseThrow();
        Organisation verein = neueOrganisation("beispielverein-engagement", OrgTyp.VEREIN);
        Organisation andereOrganisation = neueOrganisation("beispielverein-andere", OrgTyp.VEREIN);

        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName("Beispielprojekt Engagement");
        projekt.setSlug("beispielprojekt-engagement-" + UUID.randomUUID());
        projekt.setOrt("Beispielort");
        projekt.setSichtbarkeit(Sichtbarkeit.OEFFENTLICH);
        projekt.setStartDatum(LocalDate.of(2026, 6, 1));
        projekt.setEndDatum(LocalDate.of(2026, 9, 30));
        projekt = projekte.saveAndFlush(projekt);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName("Beispielpaket Engagement");
        paket.setPreisChf(new BigDecimal("1250.00"));
        paket = pakete.saveAndFlush(paket);
        gegenleistungen.speichere(paket.getId(), List.of(
                new GegenleistungEingabe("stand", 50, "Anlassgäste", "Einmal pro Saison"),
                new GegenleistungEingabe("trikot", 200, null, "Während der Saison")));

        var anfrage = anfragen.erstelle(
                paket, sponsor, verein, "Beispielanfrage", "Beispielkontakt", "kontakt@example.test", null);
        ctx.getDaten().put("engagementAnfrageId", anfrage.getId());
        ctx.getDaten().put("engagementVereinId", verein.getId());
        ctx.getDaten().put("engagementSponsorId", sponsor.getId());
        ctx.getDaten().put("engagementAndereOrgId", andereOrganisation.getId());
        ctx.getDaten().put("engagementPaketId", paket.getId());
    }

    @Dann("ist die Anfrage in der Inbox des Vereins samt Paket aufgeführt")
    public void anfrageInDerInboxMitPaket() {
        List<AnfrageView> inbox = anfragen.findeEingehendeViews(ctx.daten("engagementVereinId"));
        assertThat(inbox).anySatisfy(anfrage -> {
            assertThat(anfrage.id()).isEqualTo(ctx.<UUID>daten("engagementAnfrageId"));
            assertThat(anfrage.paketName()).isEqualTo("Beispielpaket Engagement");
        });
    }

    @Wenn("der Verein die Paket-Anfrage annimmt")
    public void vereinNimmtAnfrageAn() {
        anfragen.annehme(ctx.daten("engagementAnfrageId"), "Beispielzusage");
    }

    @Dann("enthält das Engagement die Partner, das Paket, den Betrag, die Laufzeit und die Gegenleistungen der Zusage")
    public void engagementEnthaeltDenZusagesnapshot() {
        EngagementAnsicht engagement = engagementNachAnfrage();
        assertThat(engagement.vereinId()).isEqualTo(ctx.<UUID>daten("engagementVereinId"));
        assertThat(engagement.sponsorId()).isEqualTo(ctx.<UUID>daten("engagementSponsorId"));
        assertThat(engagement.paketId()).isEqualTo(ctx.<UUID>daten("engagementPaketId"));
        assertThat(engagement.betragChf()).isEqualByComparingTo("1250.00");
        assertThat(engagement.laufzeitVon()).isEqualTo(LocalDate.of(2026, 6, 1));
        assertThat(engagement.laufzeitBis()).isEqualTo(LocalDate.of(2026, 9, 30));
        assertThat(engagement.gegenleistungen()).extracting("typCode")
                .containsExactly("stand", "trikot");
    }

    @Dann("eine spätere Paketänderung verändert das Engagement nicht")
    public void paketAenderungAendertSnapshotNicht() {
        gegenleistungen.speichere(ctx.daten("engagementPaketId"), List.of(
                new GegenleistungEingabe("trikot", 275, "Mitglieder", "Ganze Saison")));
        assertThat(engagementNachAnfrage().gegenleistungen())
                .extracting("typCode", "reichweitePersonen")
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("stand", 50),
                        org.assertj.core.groups.Tuple.tuple("trikot", 200));
    }

    @Dann("sehen Verein und Sponsor das Engagement, aber keine andere Organisation und keine öffentliche Ansicht")
    public void engagementNurFuerBeteiligteSichtbar() {
        UUID engagementId = engagementNachAnfrage().id();
        assertThat(engagements.findeNachOrganisation(ctx.daten("engagementVereinId")))
                .extracting(EngagementAnsicht::id).contains(engagementId);
        assertThat(engagements.findeNachOrganisation(ctx.daten("engagementSponsorId")))
                .extracting(EngagementAnsicht::id).contains(engagementId);
        assertThat(engagements.findeNachOrganisation(ctx.daten("engagementAndereOrgId")))
                .extracting(EngagementAnsicht::id).doesNotContain(engagementId);
        assertThat(engagements.findeVeroeffentlichte())
                .extracting(EngagementAnsicht::id).doesNotContain(engagementId);

        Organisation sponsor = organisationen.findById(ctx.daten("engagementSponsorId")).orElseThrow();
        sponsor.setBeispiel(true);
        organisationen.saveAndFlush(sponsor);
        engagementBeispielVeroeffentlichen.veroeffentlicheWennBeispiel(engagementId);
        assertThat(engagements.findeVeroeffentlichte())
                .extracting(EngagementAnsicht::id).contains(engagementId);

        Organisation verein = organisationen.findById(ctx.daten("engagementVereinId")).orElseThrow();
        verein.setStatus(OrgStatus.PENDING);
        organisationen.saveAndFlush(verein);
        assertThat(engagements.findeVeroeffentlichte())
                .extracting(EngagementAnsicht::id).doesNotContain(engagementId);
    }

    @Dann("besteht vor der Zusage kein Engagement für die Anfrage")
    @Dann("besteht weiterhin kein Engagement für die Anfrage")
    public void keinEngagementVorZusage() {
        UUID anfrageId = ctx.daten("engagementAnfrageId");
        assertThat(engagements.findeIdsNachAnfragen(List.of(anfrageId)))
                .doesNotContainKey(anfrageId);
    }

    @Wenn("der Verein die Paket-Anfrage ablehnt")
    public void vereinLehntAnfrageAb() {
        anfragen.lehneAb(ctx.daten("engagementAnfrageId"), "Beispielabsage");
    }

    private EngagementAnsicht engagementNachAnfrage() {
        UUID anfrageId = ctx.daten("engagementAnfrageId");
        UUID engagementId = engagements.findeIdsNachAnfragen(List.of(anfrageId)).get(anfrageId);
        assertThat(engagementId).as("Engagement zur angenommenen Paket-Anfrage").isNotNull();
        return engagements.findeNachId(engagementId).orElseThrow();
    }

    private Organisation neueOrganisation(String praefix, OrgTyp typ) {
        Organisation organisation = new Organisation();
        organisation.setName("Beispiel " + praefix);
        organisation.setSlug(praefix + "-" + UUID.randomUUID());
        organisation.setTyp(typ);
        if (typ == OrgTyp.VEREIN) {
            organisation.setBranche(Branche.SPORT);
        }
        organisation.setStatus(OrgStatus.ACTIVE);
        organisation.setBeispiel(true);
        return organisationen.saveAndFlush(organisation);
    }
}
