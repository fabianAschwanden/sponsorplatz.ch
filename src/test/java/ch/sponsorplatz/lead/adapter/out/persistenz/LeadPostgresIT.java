package ch.sponsorplatz.lead.adapter.out.persistenz;

import ch.sponsorplatz.lead.application.LeadEingabe;
import ch.sponsorplatz.lead.application.LeadService;
import ch.sponsorplatz.lead.application.LeadWiderrufsTokenPort;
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

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles({"prod", "funktionen-an"})
class LeadPostgresIT {

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "lead_postgres");
    }

    @Autowired private LeadService leads;
    @Autowired private LeadWiderrufsTokenPort tokens;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private JdbcTemplate jdbc;

    private UUID organisationId;
    private UUID leadId;

    @AfterEach
    void bereinigeDaten() {
        if (leadId != null) {
            jdbc.update("delete from audit_log where ziel_id = ?", leadId);
            jdbc.update("delete from lead where id = ?", leadId);
            jdbc.update("delete from einwilligung where bezug_art = 'LEAD' and bezug_id = ?", leadId);
        }
        if (organisationId != null) {
            jdbc.update("delete from organisation where id = ?", organisationId);
        }
    }

    @Test
    void speichertNurTokenHashUndLoeschtKontaktUndEinwilligungBeimWiderruf() {
        Organisation organisation = new Organisation();
        organisation.setName("Beispielorganisation");
        organisation.setSlug("beispiel-" + UUID.randomUUID());
        organisation.setTyp(OrgTyp.UNTERNEHMEN);
        organisation.setSponsorBranche(SponsorBranche.VERSICHERUNG);
        organisation.setBeispiel(true);
        organisation.setStatus(OrgStatus.ACTIVE);
        organisationId = organisationen.saveAndFlush(organisation).getId();

        String wortlaut = "Version 3: Testwortlaut";
        var ergebnis = leads.legeKontaktAn(new LeadEingabe(
                organisationId,
                LeadQuelle.VORTEILSSEITE,
                "VEREIN",
                UUID.randomUUID(),
                "Beispielvorname",
                "Beispielnachname",
                null,
                "kontakt@example.test"), true, wortlaut);
        leadId = ergebnis.leadId();
        String widerrufsToken = ergebnis.widerrufsToken();

        String gespeicherterHash = jdbc.queryForObject(
                "select widerrufs_token_hash from lead where id = ?", String.class, leadId);
        UUID einwilligungId = jdbc.queryForObject(
                "select einwilligung_id from lead where id = ?", UUID.class, leadId);

        assertThat(gespeicherterHash)
                .isEqualTo(tokens.hashe(widerrufsToken))
                .isNotEqualTo(widerrufsToken);
        assertThat(jdbc.queryForObject(
                "select count(*) from einwilligung where id = ? and bezug_art = 'LEAD' "
                        + "and bezug_id = ? and wortlaut = ? and zeitpunkt is not null",
                Integer.class, einwilligungId, leadId, wortlaut)).isEqualTo(1);

        assertThat(leads.widerrufe(widerrufsToken, "198.51.100.63")).isTrue();
        assertThat(jdbc.queryForObject(
                "select count(*) from lead where id = ?", Integer.class, leadId)).isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from einwilligung where id = ?", Integer.class, einwilligungId)).isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from audit_log where aktion = 'KONTAKT_WIDERRUFEN' "
                        + "and ziel_id = ? and benutzer_email is null and details is null",
                Integer.class, leadId)).isEqualTo(1);
    }
}
