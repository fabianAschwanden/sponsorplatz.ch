package ch.sponsorplatz.seed;

import ch.sponsorplatz.organisation.Mitgliedschaft;
import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.projekt.AssetTyp;
import ch.sponsorplatz.projekt.EntityTyp;
import ch.sponsorplatz.projekt.MedienAssetRepository;
import ch.sponsorplatz.projekt.Projekt;
import ch.sponsorplatz.projekt.ProjektRepository;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.projekt.SponsoringPaketRepository;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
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
            "schulprojekt-gesund-essen", "peer-beratungs-netzwerk", "jahrestagung-selbsthilfe");
    private static final List<String> ORGANISATIONS_SLUGS = List.of(
            "fc-beispiel-zuerich", "rehafit-bern", "mindbalance-luzern", "vitafresh-basel",
            "selbsthilfe-aargau", "muster-versicherung", "apotheke-am-platz", "bio-muster-foods");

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
    private DemoSeedRunner seed;

    @Autowired
    private ProjektRepository projekte;

    @Autowired
    private MitgliedschaftRepository mitgliedschaften;

    @Autowired
    private SponsoringPaketRepository pakete;

    @Autowired
    private GegenleistungPaketAnwendung gegenleistungAnwendung;

    @Autowired
    private MedienAssetRepository medienAssets;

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
        assertThat(pakete.findAll()).hasSize(10).allSatisfy(paket ->
                assertThat(gegenleistungAnwendung.findeNachPaket(paket.getId()))
                        .hasSizeBetween(1, 3));
    }

    @Test
    @DisplayName("Ein zweiter Lauf legt nichts doppelt an")
    void seedIstWiederholbar() {
        long vorher = medienAssets.count();

        seed.run();

        assertThat(medienAssets.count()).isEqualTo(vorher);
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
