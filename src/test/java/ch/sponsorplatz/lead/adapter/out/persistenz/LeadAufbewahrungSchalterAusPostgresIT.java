package ch.sponsorplatz.lead.adapter.out.persistenz;

import ch.sponsorplatz.lead.application.LeadAblage;
import ch.sponsorplatz.lead.application.LeadAufbewahrungService;
import ch.sponsorplatz.lead.application.LeadFunktionPort;
import ch.sponsorplatz.lead.domain.Lead;
import ch.sponsorplatz.lead.domain.LeadEinwilligung;
import ch.sponsorplatz.lead.domain.LeadQuelle;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.SponsorBranche;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("prod")
@TestPropertySource(properties = "sponsorplatz.funktion.kontakte=false")
class LeadAufbewahrungSchalterAusPostgresIT {

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "lead_aufbewahrung_schalter_aus");
    }

    @Autowired private LeadAblage ablage;
    @Autowired private LeadAufbewahrungService aufbewahrung;
    @Autowired private LeadFunktionPort funktion;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private JdbcTemplate jdbc;

    private UUID kontaktId;
    private UUID organisationsId;

    @AfterEach
    void bereinigeDaten() {
        if (kontaktId != null) {
            jdbc.update("delete from audit_log where aktion = 'KONTAKTE_ABGELAUFEN_GELOESCHT'");
            jdbc.update("delete from lead where id = ?", kontaktId);
            jdbc.update("delete from einwilligung where bezug_art = 'LEAD' and bezug_id = ?", kontaktId);
        }
        if (organisationsId != null) {
            jdbc.update("delete from organisation where id = ?", organisationsId);
        }
    }

    @Test
    void loeschtAbgelaufenenNeuenKontaktAuchBeiDeaktiviertemSchalter() {
        assertThat(funktion.istAktiv()).isFalse();

        Organisation organisation = erstelleOrganisation();
        organisationsId = organisation.getId();
        kontaktId = UUID.randomUUID();
        Instant erstelltAm = Instant.now().minus(Duration.ofDays(400));
        ablage.speichere(new Lead(
                kontaktId,
                organisationsId,
                LeadQuelle.VORTEILSSEITE,
                "VEREIN",
                UUID.randomUUID(),
                "Beispielvorname",
                "Beispielnachname",
                null,
                "beispiel@example.test",
                erstelltAm,
                "a".repeat(64),
                LeadEinwilligung.beratungsanfrage(erstelltAm, "Testwortlaut")));

        assertThat(aufbewahrung.bereinigeAbgelaufeneKontakte()).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from lead where id = ?", Integer.class, kontaktId))
                .isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from einwilligung where bezug_art = 'LEAD' and bezug_id = ?",
                Integer.class,
                kontaktId)).isZero();
    }

    private Organisation erstelleOrganisation() {
        Organisation organisation = new Organisation();
        organisation.setName("Beispielorganisation");
        organisation.setSlug("beispiel-" + UUID.randomUUID());
        organisation.setTyp(OrgTyp.UNTERNEHMEN);
        organisation.setBeispiel(true);
        organisation.setStatus(OrgStatus.ACTIVE);
        organisation.setSponsorBranche(SponsorBranche.VERSICHERUNG);
        return organisationen.saveAndFlush(organisation);
    }
}
