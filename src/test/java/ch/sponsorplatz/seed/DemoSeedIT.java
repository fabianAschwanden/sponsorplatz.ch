package ch.sponsorplatz.seed;

import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.projekt.AssetTyp;
import ch.sponsorplatz.projekt.EntityTyp;
import ch.sponsorplatz.projekt.MedienAssetRepository;
import ch.sponsorplatz.projekt.Projekt;
import ch.sponsorplatz.projekt.ProjektRepository;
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

import java.util.List;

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
            "selbsthilfe-aargau", "muster-versicherung", "toppharm-apotheken", "biosuisse-foods");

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
            assertThat(medienAssets.findByEntityTypAndEntityIdAndAssetTypOrderBySortierungAsc(
                    EntityTyp.PROJEKT, projekt.getId(), AssetTyp.COVER)).hasSize(1);
        });
        assertThat(ORGANISATIONS_SLUGS).allSatisfy(slug -> {
            Organisation organisation = organisationen.findBySlug(slug).orElseThrow();
            assertThat(medienAssets.findByEntityTypAndEntityIdAndAssetTypOrderBySortierungAsc(
                    EntityTyp.ORGANISATION, organisation.getId(), AssetTyp.LOGO)).hasSize(1);
        });
    }

    @Test
    @DisplayName("Demo-Titelbild wird als SVG-Download ausgeliefert")
    void demoTitelbildWirdAlsSvgDownloadAusgeliefert() throws Exception {
        Projekt projekt = projekte.findBySlug("sommerfest-2026").orElseThrow();
        var cover = medienAssets.findByEntityTypAndEntityIdAndAssetTypOrderBySortierungAsc(
                EntityTyp.PROJEKT, projekt.getId(), AssetTyp.COVER).getFirst();

        mockMvc.perform(get("/medien/{id}", cover.getId()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/svg+xml"))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("attachment")));
    }
}
