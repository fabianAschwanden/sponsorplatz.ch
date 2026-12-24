package ch.sponsorplatz.e2e;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.VereinsSportart;
import ch.sponsorplatz.projekt.Projekt;
import ch.sponsorplatz.projekt.ProjektRepository;
import ch.sponsorplatz.projekt.Sichtbarkeit;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.projekt.SponsoringPaketRepository;
import ch.sponsorplatz.region.application.RegionVerwaltung;
import ch.sponsorplatz.region.domain.Stufe;
import io.cucumber.java.After;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class PaketsucheSteps {

    @Autowired private E2EContext ctx;
    @Autowired private AppUserRepository benutzer;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private ProjektRepository projekte;
    @Autowired private SponsoringPaketRepository pakete;
    @Autowired private GegenleistungPaketAnwendung gegenleistungen;
    @Autowired private RegionVerwaltung regionen;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mockMvc;

    @Angenommen("eine freigeschaltete Beispielregion und Pakete geprüfter Vereine bestehen")
    public void beispieldatenFuerPaketsucheAnlegen() {
        AppUser admin = erstelleBenutzer("paketsuche-admin", PlatformRolle.PLATFORM_ADMIN);
        UUID pilotId = regionen.alleRegionen(admin.getId()).stream()
                .filter(region -> region.code().equals("pilot"))
                .findFirst()
                .orElseThrow()
                .id();
        regionen.schalteStufe(pilotId, Stufe.FINDEN_UND_ZUSAGEN, true, admin.getId());
        ctx.getDaten().put("paketsuchePilotId", pilotId);
        ctx.getDaten().put("paketsucheAdminId", admin.getId());

        erstelleVereinMitPaket("Beispielverein Volleyball", "beispielprojekt-volleyball",
                "Beispielpaket Begegnung", OrgStatus.VERIFIED, "stand");
        erstelleVereinMitPaket("Ungeprüfter Beispielverein", "ungeprueftes-beispielprojekt",
                "Ungeprüftes Beispielpaket", OrgStatus.PENDING, "stand");
    }

    @Wenn("ein geprüfter Sponsor nach «Volleyballclub in Baden» in der Pilotregion sucht")
    public void gepruefterSponsorSuchtNachOrtUndSportart() throws Exception {
        MvcResult ergebnis = mockMvc.perform(get("/paketsuche")
                        .param("q", "Volleyballclub in Baden")
                        .param("region", "pilot")
                        .with(user(E2EFixtures.SPONSOR_EMAIL)))
                .andExpect(status().isOk())
                .andReturn();
        ctx.getDaten().put("paketsucheHtml", ergebnis.getResponse().getContentAsString());
    }

    @Dann("sind erkannte Filter, Region und aktive Gegenleistung sichtbar, ungeprüfte Vereine aber nicht")
    public void trefferDetailsSindGeprueftUndEineGesperrteRegionIstNichtErreichbar() throws Exception {
        String html = ctx.daten("paketsucheHtml");
        assertThat(html)
                .contains("Beispielverein Volleyball")
                .contains("Beispielprojekt Volleyball")
                .contains("Beispielpaket Begegnung")
                .contains("Pilot")
                .contains("Stand")
                .contains("Ballsport")
                .contains("Baden")
                .doesNotContain("Ungeprüfter Beispielverein")
                .doesNotContain("Ungeprüftes Beispielpaket");

        UUID pilotId = ctx.daten("paketsuchePilotId");
        UUID adminId = ctx.daten("paketsucheAdminId");
        regionen.schalteStufe(pilotId, Stufe.FINDEN_UND_ZUSAGEN, false, adminId);
        mockMvc.perform(get("/paketsuche")
                        .param("region", "pilot")
                        .with(user(E2EFixtures.SPONSOR_EMAIL)))
                .andExpect(status().isNotFound());
    }

    @After(order = 100)
    public void bereinigeStufeZwei() {
        jdbc.update("""
                delete from region_freischaltung
                where region_id = ? and stufe = ?
                """, UUID.fromString("00000000-0000-4000-8000-000000000001"),
                Stufe.FINDEN_UND_ZUSAGEN.name());
    }

    private AppUser erstelleBenutzer(String kennung, PlatformRolle rolle) {
        AppUser benutzer = new AppUser();
        benutzer.setEmail(kennung + "-" + UUID.randomUUID() + "@e2e.test");
        benutzer.setAnzeigename("Beispielkonto");
        benutzer.setPasswortHash("test-hash");
        benutzer.setEmailVerifiziert(true);
        benutzer.setAktiv(true);
        benutzer.setPlatformRolle(rolle);
        return this.benutzer.saveAndFlush(benutzer);
    }

    private void erstelleVereinMitPaket(
            String vereinsName, String projektSlug, String paketName, OrgStatus status, String typCode) {
        Organisation verein = new Organisation();
        verein.setName(vereinsName);
        verein.setSlug("beispielverein-" + UUID.randomUUID());
        verein.setTyp(OrgTyp.VEREIN);
        verein.setBranche(Branche.SPORT);
        verein.setSportart(VereinsSportart.BALLSPORT);
        verein.setStatus(status);
        verein.setPostleitzahl("5400");
        verein.setOrt("Baden");
        verein.setBeispiel(true);
        verein = organisationen.saveAndFlush(verein);

        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName(projektSlug.equals("beispielprojekt-volleyball")
                ? "Beispielprojekt Volleyball" : "Ungeprüftes Beispielprojekt");
        projekt.setSlug(projektSlug + "-" + UUID.randomUUID());
        projekt.setBeschreibung("Fiktives Beispielprojekt für die Paketsuche.");
        projekt.setSichtbarkeit(Sichtbarkeit.OEFFENTLICH);
        projekt.setVeroeffentlichtAm(Instant.now());
        projekt = projekte.saveAndFlush(projekt);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName(paketName);
        paket.setBeschreibung("Fiktives Beispielpaket.");
        paket.setAktiv(true);
        paket = pakete.saveAndFlush(paket);
        gegenleistungen.speichere(paket.getId(),
                List.of(new GegenleistungEingabe(typCode, 40, null, "Am Beispielanlass")));
    }
}
