package ch.sponsorplatz.projekt;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.Mitgliedschaft;
import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.organisation.SponsorBranche;
import ch.sponsorplatz.organisation.VereinsSportart;
import ch.sponsorplatz.projekt.PaketsucheService;
import ch.sponsorplatz.projekt.Projekt;
import ch.sponsorplatz.projekt.ProjektRepository;
import ch.sponsorplatz.projekt.Sichtbarkeit;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.projekt.SponsoringPaketRepository;
import ch.sponsorplatz.region.application.RegionVerwaltung;
import ch.sponsorplatz.region.application.RegionView;
import ch.sponsorplatz.region.domain.Stufe;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import ch.sponsorplatz.shared.exception.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("prod")
@Transactional
class PaketsuchePostgresIT {

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "paketsuche_postgres");
    }

    @Autowired private PaketsucheService paketsuche;
    @Autowired private AppUserRepository benutzerRepository;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private MitgliedschaftRepository mitgliedschaften;
    @Autowired private ProjektRepository projekte;
    @Autowired private SponsoringPaketRepository pakete;
    @Autowired private GegenleistungPaketAnwendung gegenleistungen;
    @Autowired private RegionVerwaltung regionen;

    private String sponsorEmail;
    private UUID adminId;
    private UUID pilotId;
    private Projekt projekt;

    @BeforeEach
    void setzeSuchdatenAuf() {
        adminId = speichereBenutzer("admin-" + UUID.randomUUID() + "@example.test",
                PlatformRolle.PLATFORM_ADMIN).getId();
        RegionView pilot = regionen.alleRegionen(adminId).stream()
                .filter(region -> region.code().equals("pilot"))
                .findFirst()
                .orElseThrow();
        pilotId = pilot.id();
        regionen.schalteStufe(pilotId, Stufe.FINDEN_UND_ZUSAGEN, true, adminId);

        sponsorEmail = "sponsor-" + UUID.randomUUID() + "@example.test";
        AppUser sponsorBenutzer = speichereBenutzer(sponsorEmail, PlatformRolle.PLATFORM_SUPPORT);
        Organisation sponsor = new Organisation();
        sponsor.setName("Beispielsponsor");
        sponsor.setSlug("beispielsponsor-" + UUID.randomUUID());
        sponsor.setTyp(OrgTyp.UNTERNEHMEN);
        sponsor.setSponsorBranche(SponsorBranche.ANDERE);
        sponsor.setStatus(OrgStatus.VERIFIED);
        sponsor.setBeispiel(true);
        sponsor = organisationen.saveAndFlush(sponsor);
        fuegeMitgliedschaftHinzu(sponsorBenutzer, sponsor);

        Organisation verein = erstelleVerein(
                "Beispielverein Volleyball", VereinsSportart.BALLSPORT, OrgStatus.VERIFIED, "5400", "Baden");
        projekt = erstelleProjekt(verein, "Beispielprojekt Volleyball", "beispielprojekt-volleyball");
        SponsoringPaket aktivierbaresPaket = erstellePaket(projekt, "Beispielpaket Begegnung");
        gegenleistungen.speichere(aktivierbaresPaket.getId(),
                List.of(new GegenleistungEingabe("stand", 40, null, "Am Beispielanlass")));

        Organisation andererVerein = erstelleVerein(
                "Beispielverein Gymnastik", VereinsSportart.TURNEN_GYMNASTIK, OrgStatus.VERIFIED, "5401", "Baden");
        Projekt anderesProjekt = erstelleProjekt(andererVerein, "Beispielprojekt Gymnastik", "beispielprojekt-gymnastik");
        SponsoringPaket nichtAktivierbaresPaket = erstellePaket(anderesProjekt, "Beispielpaket Logo");
        gegenleistungen.speichere(nichtAktivierbaresPaket.getId(),
                List.of(new GegenleistungEingabe("bande", 40, null, "Während der Beispielsaison")));

        Organisation ungepruefterVerein = erstelleVerein(
                "Ungeprüfter Beispielverein", VereinsSportart.BALLSPORT, OrgStatus.PENDING, "5402", "Baden");
        Projekt ungeprueftesProjekt = erstelleProjekt(
                ungepruefterVerein, "Ungeprüftes Beispielprojekt", "ungeprueftes-beispielprojekt");
        SponsoringPaket ungeprueftesPaket = erstellePaket(ungeprueftesProjekt, "Ungeprüftes Beispielpaket");
        gegenleistungen.speichere(ungeprueftesPaket.getId(),
                List.of(new GegenleistungEingabe("stand", 20, null, "Am Beispielanlass")));
    }

    @Test
    void filtertNachRegionSportartUndAktivierbarkeitAuchKombiniert() {
        PaketsucheSeite region = paketsuche.suche(sponsorEmail, null, "pilot", null, false, 0);
        PaketsucheSeite sportart = paketsuche.suche(
                sponsorEmail, null, null, VereinsSportart.BALLSPORT, false, 0);
        PaketsucheSeite aktivierbar = paketsuche.suche(sponsorEmail, null, null, null, true, 0);
        PaketsucheSeite kombiniert = paketsuche.suche(
                sponsorEmail, "Volleyballclub in Baden", "pilot", null, true, 0);

        assertThat(region.treffer()).hasSize(2)
                .extracting(PaketsucheTreffer::vereinsName)
                .containsExactlyInAnyOrder("Beispielverein Volleyball", "Beispielverein Gymnastik");
        assertThat(sportart.treffer()).extracting(PaketsucheTreffer::vereinsName)
                .containsExactly("Beispielverein Volleyball");
        assertThat(aktivierbar.treffer()).extracting(PaketsucheTreffer::vereinsName)
                .containsExactly("Beispielverein Volleyball");
        assertThat(kombiniert.treffer()).singleElement()
                .satisfies(treffer -> {
                    assertThat(treffer.regionName()).isEqualTo("Pilot");
                    assertThat(treffer.aktiveGegenleistungen()).extracting("typCode").containsExactly("stand");
                    assertThat(treffer.vereinsName()).isEqualTo("Beispielverein Volleyball");
                });
    }

    @Test
    void verbirgtPaketeUngepruefterVereineUndSperrtUngepruefteSponsoren() {
        PaketsucheSeite seite = paketsuche.suche(sponsorEmail, null, "pilot", null, false, 0);

        assertThat(seite.treffer()).extracting(PaketsucheTreffer::vereinsName)
                .doesNotContain("Ungeprüfter Beispielverein");

        AppUser wartenderSponsor = speichereBenutzer(
                "wartender-" + UUID.randomUUID() + "@example.test", PlatformRolle.PLATFORM_SUPPORT);
        Organisation ungepruefterSponsor = new Organisation();
        ungepruefterSponsor.setName("Ungeprüfter Beispielsponsor");
        ungepruefterSponsor.setSlug("ungepruefter-sponsor-" + UUID.randomUUID());
        ungepruefterSponsor.setTyp(OrgTyp.UNTERNEHMEN);
        ungepruefterSponsor.setSponsorBranche(SponsorBranche.ANDERE);
        ungepruefterSponsor.setStatus(OrgStatus.PENDING);
        ungepruefterSponsor.setBeispiel(true);
        ungepruefterSponsor = organisationen.saveAndFlush(ungepruefterSponsor);
        fuegeMitgliedschaftHinzu(wartenderSponsor, ungepruefterSponsor);

        String email = wartenderSponsor.getEmail();
        assertThatThrownBy(() -> paketsuche.suche(email, null, null, null, true, 0))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    void liefert404WennDieGewaehlteRegionStufeZweiNichtFreigeschaltetHat() {
        regionen.schalteStufe(pilotId, Stufe.FINDEN_UND_ZUSAGEN, false, adminId);

        assertThatThrownBy(() -> paketsuche.suche(sponsorEmail, null, "pilot", null, true, 0))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void teiltErgebnisseInSeitenMitZwanzigTreffern() {
        for (int nummer = 0; nummer < 20; nummer++) {
            SponsoringPaket paket = erstellePaket(projekt, "Beispielpaket " + nummer);
            gegenleistungen.speichere(paket.getId(),
                    List.of(new GegenleistungEingabe("stand", 20, null, "Am Beispielanlass")));
        }
        for (int nummer = 0; nummer < 4; nummer++) {
            SponsoringPaket paket = erstellePaket(projekt, "Beispielpaket passiv " + nummer);
            gegenleistungen.speichere(paket.getId(),
                    List.of(new GegenleistungEingabe("bande", 20, null, "Während der Beispielsaison")));
        }

        PaketsucheSeite erste = paketsuche.suche(sponsorEmail, null, "pilot", null, true, 0);
        PaketsucheSeite zweite = paketsuche.suche(sponsorEmail, null, "pilot", null, true, 1);
        PaketsucheSeite alle = paketsuche.suche(sponsorEmail, null, "pilot", null, false, 0);
        PaketsucheSeite nurPassiveOhneFilter = paketsuche.suche(
                sponsorEmail, "Logo", "pilot", null, false, 0);
        PaketsucheSeite nurPassiveMitFilter = paketsuche.suche(
                sponsorEmail, "Logo", "pilot", null, true, 0);

        assertThat(erste.treffer()).hasSize(20);
        assertThat(erste.hatNaechsteSeite()).isTrue();
        assertThat(erste.anzahlTreffer()).isEqualTo(21);
        assertThat(zweite.treffer()).hasSize(1);
        assertThat(zweite.hatVorherigeSeite()).isTrue();
        assertThat(zweite.anzahlTreffer()).isEqualTo(21);
        assertThat(alle.anzahlTreffer()).isEqualTo(26);
        assertThat(nurPassiveOhneFilter.treffer()).hasSize(1);
        assertThat(nurPassiveMitFilter.treffer()).isEmpty();
        assertThat(nurPassiveMitFilter.anzahlTreffer()).isZero();
    }

    private AppUser speichereBenutzer(String email, PlatformRolle rolle) {
        AppUser benutzer = new AppUser();
        benutzer.setEmail(email);
        benutzer.setAnzeigename("Beispielkonto");
        benutzer.setPasswortHash("test-hash");
        benutzer.setAktiv(true);
        benutzer.setEmailVerifiziert(true);
        benutzer.setPlatformRolle(rolle);
        return benutzerRepository.saveAndFlush(benutzer);
    }

    private Organisation erstelleVerein(
            String name, VereinsSportart sportart, OrgStatus status, String plz, String ort) {
        Organisation verein = new Organisation();
        verein.setName(name);
        verein.setSlug("beispielverein-" + UUID.randomUUID());
        verein.setTyp(OrgTyp.VEREIN);
        verein.setBranche(Branche.SPORT);
        verein.setSportart(sportart);
        verein.setStatus(status);
        verein.setPostleitzahl(plz);
        verein.setOrt(ort);
        verein.setBeispiel(true);
        return organisationen.saveAndFlush(verein);
    }

    private Projekt erstelleProjekt(Organisation verein, String name, String slug) {
        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName(name);
        projekt.setSlug(slug + "-" + UUID.randomUUID());
        projekt.setBeschreibung("Fiktives Beispielprojekt für die Paketsuche.");
        projekt.setSichtbarkeit(Sichtbarkeit.OEFFENTLICH);
        projekt.setVeroeffentlichtAm(Instant.now());
        return projekte.saveAndFlush(projekt);
    }

    private SponsoringPaket erstellePaket(Projekt projekt, String name) {
        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName(name);
        paket.setBeschreibung("Fiktives Beispielpaket.");
        paket.setAktiv(true);
        return pakete.saveAndFlush(paket);
    }

    private void fuegeMitgliedschaftHinzu(AppUser benutzer, Organisation organisation) {
        Mitgliedschaft mitgliedschaft = new Mitgliedschaft();
        mitgliedschaft.setUser(benutzer);
        mitgliedschaft.setOrg(organisation);
        mitgliedschaft.setRolle(Rolle.ORG_VIEWER);
        mitgliedschaften.saveAndFlush(mitgliedschaft);
    }
}
