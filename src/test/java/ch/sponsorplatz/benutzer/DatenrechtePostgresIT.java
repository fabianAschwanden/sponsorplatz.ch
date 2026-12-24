package ch.sponsorplatz.benutzer;

import ch.sponsorplatz.audit.DatenExportService;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.OrganisationsLoeschauftragService;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("prod")
@TestPropertySource(properties = {
        "sponsorplatz.funktion.zahlung=false",
        "sponsorplatz.funktion.vertrag=false",
        "sponsorplatz.funktion.rechnung=false",
        "sponsorplatz.funktion.aufgaben=false",
        "sponsorplatz.funktion.matching=false"
})
class DatenrechtePostgresIT {

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "datenrechte_postgres");
    }

    @Autowired private AppUserRepository benutzer;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private MitgliedschaftService mitgliedschaften;
    @Autowired private DatenExportService datenExport;
    @Autowired private OrganisationsLoeschauftragService organisationsLoeschung;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void exportiertEinKontoOhneWeitereDatenAlsGueltigesJson() throws Exception {
        AppUser user = neuerBenutzer();

        var export = datenExport.exportiere(user.getId());
        var json = objectMapper.readTree(objectMapper.writeValueAsBytes(export));

        assertThat(json.path("anfragen")).isEmpty();
        assertThat(json.path("nachrichten")).isEmpty();
        assertThat(json.path("einwilligungen")).isEmpty();
        assertThat(json.toString()).doesNotContain("passwortHash", "hash-fuer-tests");
    }

    @Test
    void fuehrtOrganisationsloeschauftragMitErhaltDerPflichtbrancheAus() {
        AppUser owner = neuerBenutzer();
        Organisation verein = neueOrganisation();
        mitgliedschaften.fuegeHinzu(verein.getId(), owner.getId(), Rolle.ORG_OWNER, null);

        organisationsLoeschung.fordereAn(verein.getSlug(), owner.getId());
        var auftrag = organisationsLoeschung.offeneAuftraege().stream()
                .filter(eintrag -> eintrag.organisationId().equals(verein.getId()))
                .findFirst()
                .orElseThrow();
        organisationsLoeschung.fuehreAus(auftrag.id());

        Organisation anonymisiert = organisationen.findById(verein.getId()).orElseThrow();
        assertThat(anonymisiert.getName()).isEqualTo("Gelöschte Organisation");
        assertThat(anonymisiert.getBranche()).isEqualTo(Branche.SPORT);
        assertThat(jdbc.queryForObject(
                "select status from organisations_loeschauftrag where id = ?",
                String.class, auftrag.id())).isEqualTo("AUSGEFUEHRT");
    }

    private AppUser neuerBenutzer() {
        AppUser user = new AppUser();
        user.setEmail("datenrechte-" + UUID.randomUUID() + "@e2e.test");
        user.setPasswortHash("hash-fuer-tests");
        user.setAnzeigename("Beispiel Person");
        user.setEmailVerifiziert(true);
        return benutzer.saveAndFlush(user);
    }

    private Organisation neueOrganisation() {
        Organisation organisation = new Organisation();
        organisation.setName("Beispiel Verein");
        organisation.setSlug("datenrechte-" + UUID.randomUUID());
        organisation.setTyp(OrgTyp.VEREIN);
        organisation.setBranche(Branche.SPORT);
        organisation.setStatus(OrgStatus.VERIFIED);
        organisation.setBeispiel(true);
        return organisationen.saveAndFlush(organisation);
    }
}
