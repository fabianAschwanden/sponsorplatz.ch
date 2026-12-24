package ch.sponsorplatz.e2e;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.gegenleistung.application.GegenleistungView;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.projekt.Projekt;
import ch.sponsorplatz.projekt.ProjektRepository;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.projekt.SponsoringPaketRepository;
import ch.sponsorplatz.projekt.SponsoringPaketService;
import ch.sponsorplatz.projekt.SponsoringPaketView;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

public class GegenleistungSteps {

    @Autowired private OrganisationRepository organisationen;
    @Autowired private ProjektRepository projekte;
    @Autowired private SponsoringPaketRepository pakete;
    @Autowired private GegenleistungPaketAnwendung gegenleistungen;
    @Autowired private SponsoringPaketService paketService;
    @Autowired private AppUserRepository benutzer;
    @Autowired private MitgliedschaftService mitgliedschaften;
    @Autowired private MockMvc mockMvc;

    private UUID paketId;
    private UUID projektId;
    private UUID organisationId;
    private String orgSlug;
    private String projektSlug;
    private SponsoringPaketView sponsorAnsicht;
    private String vorschauHtml;

    @Angenommen("ein Paket mit zwei Gegenleistungen vorliegt")
    public void paketMitGegenleistungenLiegtVor() {
        Organisation verein = new Organisation();
        verein.setName("Beispielverein Gegenleistung");
        verein.setSlug("beispielverein-gegenleistung-" + UUID.randomUUID());
        verein.setTyp(OrgTyp.VEREIN);
        verein.setBranche(Branche.SPORT);
        verein.setStatus(OrgStatus.VERIFIED);
        organisationen.saveAndFlush(verein);
        organisationId = verein.getId();
        orgSlug = verein.getSlug();

        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName("Beispielprojekt Gegenleistung");
        projekt.setSlug("beispielprojekt-gegenleistung-" + UUID.randomUUID());
        projekt = projekte.saveAndFlush(projekt);
        projektId = projekt.getId();
        projektSlug = projekt.getSlug();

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

    @Wenn("die Sponsoransicht des Pakets geladen wird")
    public void sponsoransichtWirdGeladen() {
        sponsorAnsicht = paketService.findeViewsNachProjekt(projektId).getFirst();
    }

    @Dann("zeigt die Sponsoransicht {int} aktive und {int} passive Gegenleistungen")
    public void sponsoransichtZeigtAnzahlen(int aktiv, int passiv) {
        assertThat(sponsorAnsicht.aktiveGegenleistungen()).isEqualTo(aktiv);
        assertThat(sponsorAnsicht.passiveGegenleistungen()).isEqualTo(passiv);
    }

    @Dann("ist das Paket aktivierbar")
    public void paketIstAktivierbar() {
        assertThat(sponsorAnsicht.aktivierbar()).isTrue();
    }

    @Wenn("alle aktiven Gegenleistungen entfernt werden")
    public void aktiveGegenleistungenEntfernen() {
        gegenleistungen.speichere(paketId, List.of(
                new GegenleistungEingabe("trikot", 200, null, "Während der Saison")));
        sponsorAnsicht = paketService.findeViewsNachProjekt(projektId).getFirst();
    }

    @Dann("ist das Paket nicht aktivierbar")
    public void paketIstNichtAktivierbar() {
        assertThat(sponsorAnsicht.aktivierbar()).isFalse();
    }

    @Wenn("der Verein die Paketvorschau aktualisiert")
    public void paketvorschauAktualisieren() throws Exception {
        String email = "gegenleistung-" + UUID.randomUUID() + "@e2e.test";
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setAnzeigename("Beispielmitglied");
        user.setPasswortHash("test-hash");
        user = benutzer.saveAndFlush(user);
        mitgliedschaften.fuegeHinzu(organisationId, user.getId(), Rolle.ORG_OWNER, null);

        MvcResult ergebnis = mockMvc.perform(post(
                        "/organisationen/" + orgSlug + "/projekte/" + projektSlug + "/pakete/speichern")
                        .with(user(email))
                        .with(csrf())
                        .param("name", "Beispielpaket")
                        .param("gegenleistungenListe[0].typCode", "stand")
                        .param("gegenleistungenListe[0].reichweitePersonen", "50")
                        .param("gegenleistungenListe[0].verfuegbarkeit", "Einmal pro Saison")
                        .param("gegenleistungenListe[1].typCode", "trikot")
                        .param("gegenleistungenListe[1].reichweitePersonen", "200")
                        .param("gegenleistungenListe[1].verfuegbarkeit", "Während der Saison")
                        .param("gegenleistungAktion", "vorschau"))
                .andExpect(status().isOk())
                .andReturn();
        vorschauHtml = ergebnis.getResponse().getContentAsString();
    }

    @Dann("zeigt die Vorschau das Sponsor-Paket ohne JavaScript")
    public void vorschauZeigtSponsorPaketOhneJavascript() {
        assertThat(vorschauHtml).contains("So sieht ein Sponsor das Paket", "Beispielpaket", "1 aktiv, 1 passiv");
        assertThat(vorschauHtml).doesNotContain("Anfrage stellen");
    }
}
