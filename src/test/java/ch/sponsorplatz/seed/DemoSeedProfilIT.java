package ch.sponsorplatz.seed;

import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.projekt.MedienAssetRepository;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("prod")
class DemoSeedProfilIT {

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "demo_seed_ohne_demo");
    }

    @Autowired
    private OrganisationRepository organisationen;

    @Autowired
    private MedienAssetRepository medienAssets;

    @Test
    @DisplayName("Ohne Profil demo werden weder Demo-Daten noch Demo-Bilder angelegt")
    void ohneDemoProfilWerdenKeineDemoDatenAngelegt() {
        assertThat(organisationen.findBySlug("fc-beispiel-zuerich")).isEmpty();
        assertThat(medienAssets.count()).isZero();
    }
}
