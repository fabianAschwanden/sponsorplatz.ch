package ch.sponsorplatz.projekt;

import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.VereinsSportart;
import ch.sponsorplatz.region.application.StufenPruefung;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("prod")
class VereinsprofilPostgresIT {

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "vereinsprofil_postgres");
    }

    @Autowired private OrganisationRepository organisationen;
    @Autowired private EventService anlassService;
    @Autowired private EventRepository anlaesse;
    @Autowired private StufenPruefung stufenPruefung;

    @Test
    @Transactional
    void speichertVereinsprofilLeitetRegionAbUndFuehrtAnlassCrudAus() {
        Organisation verein = new Organisation();
        verein.setName("Beispielverein Integration");
        verein.setSlug("beispielverein-" + UUID.randomUUID());
        verein.setTyp(OrgTyp.VEREIN);
        verein.setBranche(Branche.SPORT);
        verein.setSportart(VereinsSportart.BALLSPORT);
        verein.setMitgliederzahl(42);
        verein.setPostleitzahl("8001");
        verein.setOrt("Zürich");
        verein.setStatus(OrgStatus.VERIFIED);
        verein = organisationen.saveAndFlush(verein);

        Organisation geladen = organisationen.findById(verein.getId()).orElseThrow();
        assertThat(geladen.getSportart()).isEqualTo(VereinsSportart.BALLSPORT);
        assertThat(geladen.getMitgliederzahl()).isEqualTo(42);
        assertThat(stufenPruefung.findeRegionNameZuPlz(geladen.getPostleitzahl())).contains("Pilot");

        Event anlass = anlassService.erstelle(verein.getId(), "Beispielanlass", null, "Zürich",
                LocalDate.now().plusDays(5), null, null);
        UUID anlassId = anlass.getId();
        anlassService.aktualisiere(verein.getId(), anlassId, "Geänderter Beispielanlass", null, "Bern",
                LocalDate.now().minusDays(1), null, null);
        assertThat(anlaesse.findById(anlassId)).get()
                .extracting(Event::getName, Event::getOrt, Event::getDatum)
                .containsExactly("Geänderter Beispielanlass", "Bern", LocalDate.now().minusDays(1));

        anlassService.loesche(verein.getId(), anlassId);
        assertThat(anlaesse.findById(anlassId)).isEmpty();
    }
}
