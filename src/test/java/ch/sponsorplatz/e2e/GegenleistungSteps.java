package ch.sponsorplatz.e2e;

import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.gegenleistung.application.GegenleistungView;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.projekt.Projekt;
import ch.sponsorplatz.projekt.ProjektRepository;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.projekt.SponsoringPaketRepository;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

public class GegenleistungSteps {

    @Autowired private OrganisationRepository organisationen;
    @Autowired private ProjektRepository projekte;
    @Autowired private SponsoringPaketRepository pakete;
    @Autowired private GegenleistungPaketAnwendung gegenleistungen;

    private UUID paketId;

    @Angenommen("ein Paket mit zwei Gegenleistungen vorliegt")
    public void paketMitGegenleistungenLiegtVor() {
        Organisation verein = new Organisation();
        verein.setName("Beispielverein Gegenleistung");
        verein.setSlug("beispielverein-gegenleistung-" + UUID.randomUUID());
        verein.setTyp(OrgTyp.VEREIN);
        verein.setBranche(Branche.SPORT);
        verein.setStatus(OrgStatus.VERIFIED);
        organisationen.saveAndFlush(verein);

        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName("Beispielprojekt Gegenleistung");
        projekt.setSlug("beispielprojekt-gegenleistung-" + UUID.randomUUID());
        projekte.saveAndFlush(projekt);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName("Beispielpaket");
        paket.setGegenleistungen("Bestehende Angabe bleibt unverändert");
        paketId = pakete.saveAndFlush(paket).getId();
        gegenleistungen.speichere(paketId, List.of(
                new GegenleistungEingabe("stand", 50, "Anlassgäste", "Einmal pro Saison"),
                new GegenleistungEingabe("trikot", 200, null, "Während der Saison")));
    }

    @Wenn("der Verein die Gegenleistungen ändert und umordnet")
    public void gegenleistungenAendernUndUmordnen() {
        gegenleistungen.speichere(paketId, List.of(
                new GegenleistungEingabe("trikot", 250, "Mitglieder", "Ganze Saison"),
                new GegenleistungEingabe("stand", 75, null, "Zwei Anlässe")));
    }

    @Dann("sind alle Gegenleistungen in der geänderten Reihenfolge und mit ihren Katalogtypen gespeichert")
    public void gegenleistungenSindGeordnetGespeichert() {
        List<GegenleistungView> gespeicherteGegenleistungen = gegenleistungen.findeNachPaket(paketId);
        assertThat(gespeicherteGegenleistungen).extracting(GegenleistungView::typCode)
                .containsExactly("trikot", "stand");
        assertThat(gespeicherteGegenleistungen).extracting(GegenleistungView::aktiv)
                .containsExactly(false, true);
        assertThat(gespeicherteGegenleistungen.getFirst().reichweitePersonen()).isEqualTo(250);
        assertThat(gespeicherteGegenleistungen.getFirst().verfuegbarkeit()).isEqualTo("Ganze Saison");
    }

    @Dann("die bestehenden Freitextangaben des Pakets bleiben erhalten")
    public void freitextBleibtUnveraendert() {
        assertThat(pakete.findById(paketId).orElseThrow().getGegenleistungen())
                .isEqualTo("Bestehende Angabe bleibt unverändert");
    }
}
