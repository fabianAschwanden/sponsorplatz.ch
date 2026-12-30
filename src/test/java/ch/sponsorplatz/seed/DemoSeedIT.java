package ch.sponsorplatz.seed;

import ch.sponsorplatz.organisation.Mitgliedschaft;
import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.region.application.StufenPruefung;
import ch.sponsorplatz.region.domain.Stufe;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.projekt.AssetTyp;
import ch.sponsorplatz.projekt.EntityTyp;
import ch.sponsorplatz.projekt.Event;
import ch.sponsorplatz.projekt.MedienAssetRepository;
import ch.sponsorplatz.projekt.Projekt;
import ch.sponsorplatz.projekt.ProjektRepository;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.projekt.SponsoringPaketRepository;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteAblage;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteDaten;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteService;
import ch.sponsorplatz.vorteilsseite.domain.VorteilArt;
import ch.sponsorplatz.vorteilsseite.domain.VorteilsseiteStatus;
import ch.sponsorplatz.projekt.EventRepository;
import ch.sponsorplatz.sponsorart.application.SponsorArtAnwendung;
import ch.sponsorplatz.sponsorart.domain.SponsorArt;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithUserDetails;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Der Demo-Seed gegen eine echte PostgreSQL-Datenbank mit allen Migrationen.
 *
 * <p>{@link DemoSeedRunnerTest} prüft den Seed nur gegen Mocks. Die Regeln der
 * Datenbank (etwa {@code chk_branche_pro_typ}) greifen dort nicht; so blieb
 * unbemerkt, dass der Seed an ihnen scheiterte und die Anwendung mit den
 * Profilen {@code prod} und {@code demo} nicht startete.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"prod", "demo"})
class DemoSeedIT {

    private static final List<String> PROJEKT_SLUGS = List.of(
            "sommerfest-2026", "junioren-camp-2026", "aqua-reha-programm", "bewegungstag-fuer-alle",
            "achtsamkeits-retreat", "resilienz-kurs-herbst", "kochkurs-herbst-winter",
            "schulprojekt-gesund-essen", "peer-beratungs-netzwerk", "jahrestagung-selbsthilfe",
            "turnfest-musterdorf");
    private static final List<String> ORGANISATIONS_SLUGS = List.of(
            "fc-beispiel-zuerich", "rehafit-bern", "mindbalance-luzern", "vitafresh-basel",
            "selbsthilfe-aargau", "muster-versicherung", "apotheke-am-platz", "bio-muster-foods",
            "turnverein-musterdorf", "beispielmarke", "muster-agentur");

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "demo_seed");
    }

    @Autowired
    private OrganisationRepository organisationen;

    @Autowired
    private AppUserRepository benutzer;

    @Autowired
    private DemoSeedRunner seed;

    @Autowired
    private ProjektRepository projekte;

    @Autowired
    private EventRepository events;

    @Autowired
    private MitgliedschaftRepository mitgliedschaften;

    @Autowired
    private SponsoringPaketRepository pakete;

    @Autowired
    private GegenleistungPaketAnwendung gegenleistungAnwendung;

    @Autowired
    private MedienAssetRepository medienAssets;

    @Autowired
    private VorteilsseiteAblage vorteilsseiten;

    @Autowired
    private SponsorArtAnwendung sponsorArten;

    @Autowired
    private StufenPruefung stufenPruefung;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Der Seed läuft beim Start durch: Vereine und Sponsoren sind in der Datenbank")
    void seedLaeuftDurch() {
        List<Organisation> alle = organisationen.findAll();

        assertThat(alle).filteredOn(o -> o.getTyp() == OrgTyp.VEREIN).hasSizeGreaterThanOrEqualTo(5);
        assertThat(alle).filteredOn(o -> o.getTyp() == OrgTyp.UNTERNEHMEN)
                .hasSizeGreaterThanOrEqualTo(3)
                .allSatisfy(o -> assertThat(o.getSponsorBranche()).isNotNull());
        assertThat(organisationen.findBySlug("apotheke-am-platz"))
                .get().extracting(Organisation::getName).isEqualTo("Apotheke am Platz");
        assertThat(organisationen.findBySlug("bio-muster-foods"))
                .get().extracting(Organisation::getName).isEqualTo("Bio Muster Foods");
        assertThat(pakete.findAll()).hasSize(12).allSatisfy(paket ->
                assertThat(gegenleistungAnwendung.findeNachPaket(paket.getId()))
                        .hasSizeBetween(1, 3));
    }

    @Test
    @DisplayName("Die Beispielvereine liegen in einer für die Suche freigeschalteten Region")
    void beispielvereineSindInSuchregionFreigeschaltet() {
        assertThat(List.of("8001", "3000", "6000", "4000", "5000"))
                .allSatisfy(plz -> assertThat(
                        stufenPruefung.istFreigeschaltet(Stufe.FINDEN_UND_ZUSAGEN, plz)).isTrue());
    }

    @Test
    @WithUserDetails("demo@sponsorplatz.ch")
    @DisplayName("Das Demo-Sponsorkonto ist Owner der Beispielmarke und erreicht ihr Cockpit")
    void beispielmarkeCockpitIstFuerDemoSponsorkontoErreichbar() throws Exception {
        Organisation marke = organisationen.findBySlug("beispielmarke").orElseThrow();
        UUID demoUserId = benutzer.findByEmail("demo@sponsorplatz.ch").orElseThrow().getId();

        assertThat(mitgliedschaften.existsByUserIdAndOrgIdAndRolle(
                demoUserId, marke.getId(), Rolle.ORG_OWNER)).isTrue();
        mockMvc.perform(get("/organisationen/{slug}/cockpit", marke.getSlug()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Turnverein Musterdorf hat eine freigegebene Vorteilsseite mit Anlass und Beispielmarkierung")
    void musterdorfDemoDatenSindVollstaendig() throws Exception {
        Organisation verein = organisationen.findBySlug("turnverein-musterdorf").orElseThrow();
        Organisation agentur = organisationen.findBySlug("muster-agentur").orElseThrow();
        Organisation marke = organisationen.findBySlug("beispielmarke").orElseThrow();
        Projekt projekt = projekte.findBySlug("turnfest-musterdorf").orElseThrow();
        var event = events.findBySlug("turnfest-musterdorf").orElseThrow();
        VorteilsseiteDaten seite = vorteilsseiten.findeNachKurzlink(VorteilsseiteService.BEISPIEL_KURZLINK)
                .orElseThrow();

        assertThat(verein.getName()).isEqualTo("Turnverein Musterdorf");
        assertThat(verein.isBeispiel()).isTrue();
        assertThat(verein.getSportart()).isEqualTo(ch.sponsorplatz.organisation.VereinsSportart.TURNEN_GYMNASTIK);
        assertThat(verein.getMitgliederzahl()).isEqualTo(150);
        assertThat(verein.getPostleitzahl()).isEqualTo("5000");
        assertThat(agentur.isBeispiel()).isTrue();
        var profil = sponsorArten.profil(
                agentur.getSlug(), benutzer.findByEmail("demo@sponsorplatz.ch").orElseThrow().getId());
        assertThat(profil.art()).isEqualTo(SponsorArt.AGENTUR);
        assertThat(profil.markeId()).isEqualTo(marke.getId());
        assertThat(projekt.getOrg().getId()).isEqualTo(verein.getId());
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM sponsoring_anfrage
                 WHERE anfragender_org_id = ? AND empfaenger_org_id = ? AND status = 'ANGENOMMEN'
                """, Long.class, agentur.getId(), verein.getId())).isEqualTo(1);
        assertThat(pakete.findByProjektIdOrderBySortierungAsc(projekt.getId()))
                .hasSize(2)
                .allSatisfy(paket -> assertThat(gegenleistungAnwendung.uebersicht(paket.getId()).aktivierbar())
                        .isTrue());
        assertThat(gegenleistungAnwendung.findeNachPaket(
                pakete.findByProjektIdOrderBySortierungAsc(projekt.getId()).getFirst().getId()))
                .extracting(gegenleistung -> gegenleistung.aktiv())
                .contains(true, false);
        assertThat(event.getDatum()).isAfter(java.time.LocalDate.now());
        assertThat(event.getOrt()).isEqualTo("Musterdorf");
        assertThat(seite.seite().status()).isEqualTo(VorteilsseiteStatus.FREIGEGEBEN);
        assertThat(seite.seite().partnerinMitNamen()).isFalse();
        assertThat(seite.seite().freigabeVereinAm()).isNotNull();
        assertThat(seite.seite().freigabePartnerAm()).isNotNull();
        assertThat(seite.seite().vorteile()).extracting(vorteil -> vorteil.art())
                .containsExactlyInAnyOrder(VorteilArt.values());

        String html = mockMvc.perform(get("/kunde/?kunde=ja"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("Turnverein Musterdorf", "class=\"beispiel-badge\"",
                "data-weg-waehlen=\"partnerin\"", "/js/vorteilsseite-weiche.js")
                .doesNotContain("Muster Agentur", "/css/vorteilsseite.css");
        String teilenHtml = mockMvc.perform(get("/kunde/?fuer=vorstand"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(teilenHtml).contains("Turnverein Musterdorf", "id=\"kit\" open");
    }

    @Test
    @WithUserDetails("demo@sponsorplatz.ch")
    @DisplayName("Vereinsprofil und Marktplatz kennzeichnen Demo-Daten")
    void oeffentlicheAnsichtenKennzeichnenDemoDaten() throws Exception {
        String profil = mockMvc.perform(get("/vereine/turnverein-musterdorf"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(profil).contains("Turnverein Musterdorf", "class=\"beispiel-badge\"");
    }

    @Test
    @WithUserDetails("demo@sponsorplatz.ch")
    @DisplayName("Der Marktplatz kennzeichnet Demo-Projekte")
    void marktplatzKennzeichnetDemoProjekte() throws Exception {
        String html = mockMvc.perform(get("/marktplatz"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("Turnfest im Musterdorf", "class=\"beispiel-badge\"");
    }

    @Test
    @DisplayName("Ein zweiter Lauf legt nichts doppelt an")
    void seedIstWiederholbar() {
        long vorher = medienAssets.count();
        long organisationsVorher = organisationen.count();
        long projekteVorher = projekte.count();
        long paketeVorher = pakete.count();
        long anlaesseVorher = events.count();
        long anfragenVorher = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sponsoring_anfrage", Long.class);
        long gegenleistungenVorher = jdbc.queryForObject("SELECT COUNT(*) FROM gegenleistung", Long.class);
        long vorteileVorher = jdbc.queryForObject("SELECT COUNT(*) FROM vorteil", Long.class);
        int markenMitgliedschaftenVorher = mitgliedschaften.findByOrgId(
                organisationen.findBySlug("beispielmarke").orElseThrow().getId()).size();

        seed.run();

        assertThat(medienAssets.count()).isEqualTo(vorher);
        assertThat(organisationen.count()).isEqualTo(organisationsVorher);
        assertThat(projekte.count()).isEqualTo(projekteVorher);
        assertThat(pakete.count()).isEqualTo(paketeVorher);
        assertThat(events.count()).isEqualTo(anlaesseVorher);
        Event anlass = events.findBySlug("turnfest-musterdorf").orElseThrow();
        assertThat(medienAssets.findByEntityTypAndEntityIdAndAssetTypOrderBySortierungAsc(
                EntityTyp.EVENT, anlass.getId(), AssetTyp.COVER)).hasSize(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sponsoring_anfrage", Long.class))
                .isEqualTo(anfragenVorher);
        assertThat(mitgliedschaften.findByOrgId(
                organisationen.findBySlug("beispielmarke").orElseThrow().getId()))
                .hasSize(markenMitgliedschaftenVorher);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM gegenleistung", Long.class))
                .isEqualTo(gegenleistungenVorher);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM vorteil", Long.class)).isEqualTo(vorteileVorher);
    }

    @Test
    @DisplayName("Der Seed ergänzt fehlende Gegenleistungen, den Beispielanlass und die Vorteilsseite idempotent")
    void seedErgaenztBestehendeDemodaten() {
        Projekt projekt = projekte.findBySlug("turnfest-musterdorf").orElseThrow();
        SponsoringPaket paket = pakete.findByProjektIdOrderBySortierungAsc(projekt.getId()).getFirst();
        Projekt bestaendesProjekt = projekte.findBySlug("sommerfest-2026").orElseThrow();
        SponsoringPaket bestehendesPaket =
                pakete.findByProjektIdOrderBySortierungAsc(bestaendesProjekt.getId()).getFirst();
        jdbc.update("DELETE FROM gegenleistung WHERE paket_id = ?", paket.getId());
        jdbc.update("DELETE FROM gegenleistung WHERE paket_id = ?", bestehendesPaket.getId());
        jdbc.update("""
                DELETE FROM vorteil
                 WHERE vorteilsseite_id = (SELECT id FROM vorteilsseite WHERE kurzlink = ?)
                """, VorteilsseiteService.BEISPIEL_KURZLINK);
        jdbc.update("DELETE FROM vorteilsseite WHERE kurzlink = ?", VorteilsseiteService.BEISPIEL_KURZLINK);
        jdbc.update("DELETE FROM event WHERE slug = ?", "turnfest-musterdorf");

        seed.run();
        assertThat(gegenleistungAnwendung.findeNachPaket(paket.getId())).isNotEmpty();
        assertThat(gegenleistungAnwendung.findeNachPaket(bestehendesPaket.getId())).isNotEmpty();
        assertThat(events.findBySlug("turnfest-musterdorf")).isPresent();
        Event anlass = events.findBySlug("turnfest-musterdorf").orElseThrow();
        assertThat(medienAssets.findByEntityTypAndEntityIdAndAssetTypOrderBySortierungAsc(
                EntityTyp.EVENT, anlass.getId(), AssetTyp.COVER)).hasSize(1);
        assertThat(vorteilsseiten.findeNachKurzlink(VorteilsseiteService.BEISPIEL_KURZLINK)).isPresent();
        long vorteileNachErgaenzung = jdbc.queryForObject(
                "SELECT COUNT(*) FROM vorteil WHERE vorteilsseite_id = "
                        + "(SELECT id FROM vorteilsseite WHERE kurzlink = ?)",
                Long.class, VorteilsseiteService.BEISPIEL_KURZLINK);
        long anlaesseNachErgaenzung = events.count();

        seed.run();

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM vorteil WHERE vorteilsseite_id = "
                        + "(SELECT id FROM vorteilsseite WHERE kurzlink = ?)",
                Long.class, VorteilsseiteService.BEISPIEL_KURZLINK)).isEqualTo(vorteileNachErgaenzung);
        assertThat(events.count()).isEqualTo(anlaesseNachErgaenzung);
    }

    @Test
    @DisplayName("Jedes Demo-Projekt erhält genau ein Cover und jede Demo-Organisation genau ein Logo")
    void seedErstelltAlleDemoBilder() {
        assertThat(PROJEKT_SLUGS).allSatisfy(slug -> {
            Projekt projekt = projekte.findBySlug(slug).orElseThrow();
            var covers = medienAssets.findByEntityTypAndEntityIdAndAssetTypOrderBySortierungAsc(
                    EntityTyp.PROJEKT, projekt.getId(), AssetTyp.COVER);
            assertThat(covers).hasSize(1);
            assertThat(covers.getFirst().getDateiname()).isEqualTo(slug + ".jpg");
            assertThat(covers.getFirst().getContentType()).isEqualTo("image/jpeg");
        });
        assertThat(ORGANISATIONS_SLUGS).allSatisfy(slug -> {
            Organisation organisation = organisationen.findBySlug(slug).orElseThrow();
            var logos = medienAssets.findByEntityTypAndEntityIdAndAssetTypOrderBySortierungAsc(
                    EntityTyp.ORGANISATION, organisation.getId(), AssetTyp.LOGO);
            assertThat(logos).hasSize(1);
            assertThat(logos.getFirst().getDateiname()).isEqualTo(slug + ".svg");
            assertThat(logos.getFirst().getContentType()).isEqualTo("image/svg+xml");
        });
        Event anlass = events.findBySlug("turnfest-musterdorf").orElseThrow();
        var bilder = medienAssets.findByEntityTypAndEntityIdAndAssetTypOrderBySortierungAsc(
                EntityTyp.EVENT, anlass.getId(), AssetTyp.COVER);
        assertThat(bilder).hasSize(1);
        assertThat(bilder.getFirst().getDateiname()).isEqualTo("turnfest-musterdorf.jpg");
        assertThat(bilder.getFirst().getContentType()).isEqualTo("image/jpeg");
    }

    @Test
    @Transactional
    @DisplayName("Alte Sponsor-Slugs werden ohne Duplikate umbenannt und Beziehungen bleiben erhalten")
    void alteSponsorSlugsWerdenWiederholbarUmbenannt() {
        List<Organisation> organisationenVorher = new ArrayList<>();
        List<List<UUID>> mitgliedschaftIdsVorher = new ArrayList<>();
        List<UUID> paketIds = new ArrayList<>();

        for (DemoSeedRunner.DemoOrganisationUmbenennung umbenennung
                : DemoSeedRunner.DEMO_ORGANISATIONS_UMBENENNUNGEN) {
            Organisation organisation = organisationen.findBySlug(umbenennung.neuerSlug()).orElseThrow();
            organisation.setSlug(umbenennung.alterSlug());
            organisation.setName("Alte Beispielorganisation");
            organisationen.saveAndFlush(organisation);
            organisationenVorher.add(organisation);

            mitgliedschaftIdsVorher.add(mitgliedschaften.findByOrgId(organisation.getId()).stream()
                    .map(Mitgliedschaft::getId).toList());

            Projekt projekt = new Projekt();
            projekt.setOrg(organisation);
            projekt.setName("Beispielprojekt zur Umbenennung");
            projekt.setSlug("umbenennung-" + umbenennung.neuerSlug());
            projekte.saveAndFlush(projekt);

            SponsoringPaket paket = new SponsoringPaket();
            paket.setProjekt(projekt);
            paket.setName("Beispielpaket zur Umbenennung");
            paket.setPreisChf(new BigDecimal("100.00"));
            paketIds.add(pakete.saveAndFlush(paket).getId());
        }

        seed.run();
        seed.run();

        for (int i = 0; i < DemoSeedRunner.DEMO_ORGANISATIONS_UMBENENNUNGEN.size(); i++) {
            DemoSeedRunner.DemoOrganisationUmbenennung umbenennung =
                    DemoSeedRunner.DEMO_ORGANISATIONS_UMBENENNUNGEN.get(i);
            Organisation vorher = organisationenVorher.get(i);
            Organisation nachher = organisationen.findBySlug(umbenennung.neuerSlug()).orElseThrow();

            assertThat(organisationen.findBySlug(umbenennung.alterSlug())).isEmpty();
            assertThat(nachher.getId()).isEqualTo(vorher.getId());
            assertThat(nachher.getName()).isEqualTo(umbenennung.neuerName());
            assertThat(organisationen.findAll()).filteredOn(o -> o.getSlug().equals(umbenennung.neuerSlug()))
                    .hasSize(1);
            assertThat(mitgliedschaften.findByOrgId(nachher.getId()))
                    .extracting(Mitgliedschaft::getId).containsExactlyElementsOf(mitgliedschaftIdsVorher.get(i));

            Projekt projekt = projekte.findBySlug("umbenennung-" + umbenennung.neuerSlug()).orElseThrow();
            assertThat(projekt.getOrg().getId()).isEqualTo(nachher.getId());
            assertThat(pakete.findByProjektIdOrderBySortierungAsc(projekt.getId()))
                    .extracting(SponsoringPaket::getId).containsExactly(paketIds.get(i));
        }
    }

    @Test
    @DisplayName("Demo-Titelbild wird als JPEG inline ausgeliefert")
    void demoTitelbildWirdAlsJpegInlineAusgeliefert() throws Exception {
        Projekt projekt = projekte.findBySlug("sommerfest-2026").orElseThrow();
        var cover = medienAssets.findByEntityTypAndEntityIdAndAssetTypOrderBySortierungAsc(
                EntityTyp.PROJEKT, projekt.getId(), AssetTyp.COVER).getFirst();

        mockMvc.perform(get("/medien/{id}", cover.getId()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(header().string("Content-Disposition", "inline"));
    }

    @Test
    @DisplayName("Demo-Logo wird weiterhin als SVG-Anhang ausgeliefert")
    void demoLogoWirdAlsSvgAnhangAusgeliefert() throws Exception {
        Organisation organisation = organisationen.findBySlug("fc-beispiel-zuerich").orElseThrow();
        var logo = medienAssets.findByEntityTypAndEntityIdAndAssetTypOrderBySortierungAsc(
                EntityTyp.ORGANISATION, organisation.getId(), AssetTyp.LOGO).getFirst();

        mockMvc.perform(get("/medien/{id}", logo.getId()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/svg+xml"))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("attachment")));
    }
}
