package ch.sponsorplatz.e2e;

import ch.sponsorplatz.anfrage.AnfrageStatus;
import ch.sponsorplatz.anfrage.AnfrageView;
import ch.sponsorplatz.anfrage.SponsoringAnfrage;
import ch.sponsorplatz.anfrage.SponsoringAnfrageService;
import ch.sponsorplatz.engagement.application.EngagementAbfragen;
import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.SponsorBranche;
import ch.sponsorplatz.projekt.Projekt;
import ch.sponsorplatz.projekt.ProjektRepository;
import ch.sponsorplatz.projekt.Sichtbarkeit;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.projekt.SponsoringPaketRepository;
import ch.sponsorplatz.projekt.SponsoringPaketService;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class GefuehrteAnfrageSteps {

    @Autowired private E2EContext ctx;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private ProjektRepository projekte;
    @Autowired private SponsoringPaketRepository pakete;
    @Autowired private SponsoringPaketService paketService;
    @Autowired private SponsoringAnfrageService anfragen;
    @Autowired private GegenleistungPaketAnwendung gegenleistungen;
    @Autowired private EngagementAbfragen engagements;

    @Angenommen("ein aktivierbares öffentliches Beispielpaket vorliegt")
    public void paketVorbereiten() {
        Organisation sponsor = organisationen.findBySlug("muster-versicherung").orElseThrow();
        Organisation verein = neueOrganisation("beispielverein-gefuehrte-anfrage", OrgTyp.VEREIN);

        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName("Beispielprojekt Geführte Anfrage");
        projekt.setSlug("beispielprojekt-gefuehrte-anfrage-" + UUID.randomUUID());
        projekt.setSichtbarkeit(Sichtbarkeit.OEFFENTLICH);
        projekt = projekte.saveAndFlush(projekt);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName("Beispielpaket Geführte Anfrage");
        paket.setPreisChf(new BigDecimal("750.00"));
        paket = pakete.saveAndFlush(paket);
        gegenleistungen.speichere(paket.getId(),
                List.of(new GegenleistungEingabe("stand", 50, "Beispielgäste", "Einmal pro Saison")));

        ctx.getDaten().put("gefuehrteAnfrageVereinId", verein.getId());
        ctx.getDaten().put("gefuehrteAnfrageSponsorId", sponsor.getId());
        ctx.getDaten().put("gefuehrteAnfragePaketId", paket.getId());
        ctx.getDaten().put("gefuehrteAnfrageKontaktEmail", "kontakt-" + UUID.randomUUID() + "@e2e.test");
    }

    @Dann("zeigt die Anfrage die Gegenleistungen des Pakets")
    public void paketGegenleistungenAnzeigen() {
        var info = paketService.findePaketAnfrageInfo(ctx.daten("gefuehrteAnfragePaketId"));
        assertThat(info.uebersicht().aktivierbar()).isTrue();
        assertThat(info.uebersicht().gegenleistungen())
                .extracting("typCode", "reichweitePersonen", "verfuegbarkeit")
                .containsExactly(org.assertj.core.groups.Tuple.tuple(
                        "stand", 50, "Einmal pro Saison"));
    }

    @Wenn("der Sponsor eine Anfrage mit Kontaktperson stellt")
    public void sponsorStelltAnfrage() {
        SponsoringPaket paket = pakete.findById(ctx.daten("gefuehrteAnfragePaketId")).orElseThrow();
        Organisation sponsor = organisationen.findById(ctx.daten("gefuehrteAnfrageSponsorId")).orElseThrow();
        Organisation verein = organisationen.findById(ctx.daten("gefuehrteAnfrageVereinId")).orElseThrow();
        SponsoringAnfrage anfrage = anfragen.erstelle(
                paket, sponsor, verein, "Beispielnachricht zur Anfrage",
                "Beispielkontakt", ctx.daten("gefuehrteAnfrageKontaktEmail"), null);
        ctx.getDaten().put("gefuehrteAnfrageId", anfrage.getId());
    }

    @Dann("wird eine zweite offene Anfrage zum gleichen Paket abgewiesen")
    public void zweiteOffeneAnfrageAbweisen() {
        SponsoringPaket paket = pakete.findById(ctx.daten("gefuehrteAnfragePaketId")).orElseThrow();
        Organisation sponsor = organisationen.findById(ctx.daten("gefuehrteAnfrageSponsorId")).orElseThrow();
        Organisation verein = organisationen.findById(ctx.daten("gefuehrteAnfrageVereinId")).orElseThrow();
        assertThatThrownBy(() -> anfragen.erstelle(
                paket, sponsor, verein, "Noch eine Beispielnachricht",
                "Beispielkontakt", ctx.daten("gefuehrteAnfrageKontaktEmail"), null))
                .isInstanceOf(IllegalStateException.class);
    }

    @Wenn("die Vereinsseite diese Beispielanfrage annimmt")
    public void vereinNimmtAnfrageAn() {
        anfragen.annehme(ctx.daten("gefuehrteAnfrageId"), "Beispielzusage");
    }

    @Dann("sieht der Sponsor die Antwort und das Engagement besteht")
    public void sponsorSiehtAntwortUndEngagement() {
        AnfrageView anfrage = anfragen.findeViewNachId(ctx.daten("gefuehrteAnfrageId"));
        assertThat(anfrage.status()).isEqualTo(AnfrageStatus.ANGENOMMEN);
        assertThat(anfrage.antwort()).isEqualTo("Beispielzusage");
        assertThat(engagements.findeIdsNachAnfragen(List.of(anfrage.id()))
                .get(anfrage.id())).isNotNull();
    }

    @Wenn("die Vereinsseite diese Beispielanfrage mit Grund ablehnt")
    public void vereinLehntAnfrageAb() {
        anfragen.lehneAb(ctx.daten("gefuehrteAnfrageId"), "Beispielgrund für die Ablehnung");
    }

    @Dann("sieht der Sponsor die Ablehnung mit Grund")
    public void sponsorSiehtAblehnung() {
        AnfrageView anfrage = anfragen.findeViewNachId(ctx.daten("gefuehrteAnfrageId"));
        assertThat(anfrage.status()).isEqualTo(AnfrageStatus.ABGELEHNT);
        assertThat(anfrage.antwort()).isEqualTo("Beispielgrund für die Ablehnung");
    }

    @Dann("ist nur dieser Sponsor für eine Kontakt-Anfrage verbunden")
    public void verbundenerSponsorBegrenztKontaktanfrage() {
        UUID vereinId = ctx.daten("gefuehrteAnfrageVereinId");
        UUID verbundenerSponsorId = ctx.daten("gefuehrteAnfrageSponsorId");
        Organisation andererSponsor = neueOrganisation("beispielsponsor-unverbunden", OrgTyp.UNTERNEHMEN);
        assertThat(anfragen.findeVerbundeneSponsorIds(vereinId)).contains(verbundenerSponsorId)
                .doesNotContain(andererSponsor.getId());

        assertThatThrownBy(() -> anfragen.erstelleKontaktAnfrage(
                organisationen.findById(vereinId).orElseThrow(), andererSponsor,
                "Beispielbetreff", "Beispielnachricht", "Beispielkontakt",
                "kontakt@example.test", null, null))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);

        SponsoringAnfrage kontaktAnfrage = anfragen.erstelleKontaktAnfrage(
                organisationen.findById(vereinId).orElseThrow(),
                organisationen.findById(verbundenerSponsorId).orElseThrow(),
                "Beispielbetreff", "Beispielnachricht", "Beispielkontakt",
                "kontakt@example.test", null, null);
        assertThat(kontaktAnfrage.getStatus()).isEqualTo(AnfrageStatus.NEU);
    }

    private Organisation neueOrganisation(String praefix, OrgTyp typ) {
        Organisation organisation = new Organisation();
        organisation.setName("Beispiel " + praefix);
        organisation.setSlug(praefix + "-" + UUID.randomUUID());
        organisation.setTyp(typ);
        if (typ == OrgTyp.UNTERNEHMEN) {
            organisation.setSponsorBranche(SponsorBranche.BERATUNG);
        }
        organisation.setStatus(OrgStatus.ACTIVE);
        organisation.setBeispiel(true);
        if (typ == OrgTyp.VEREIN) {
            organisation.setBranche(Branche.SPORT);
        }
        return organisationen.saveAndFlush(organisation);
    }
}
