package ch.sponsorplatz.benutzer;

import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@ActiveProfiles("prod")
class AnmeldeDatenbankPostgresIT extends AnmeldeDatenbankTestSupport {

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "anmelde_datenbank_postgres");
    }
}
