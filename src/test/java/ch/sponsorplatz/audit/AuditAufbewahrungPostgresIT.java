package ch.sponsorplatz.audit;

import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Clock;
import java.time.Instant;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("prod")
class AuditAufbewahrungPostgresIT {

    private static final Instant JETZT = Instant.parse("2026-12-01T10:00:00Z");

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "audit_aufbewahrung_postgres");
    }

    @Autowired private AuditAufbewahrungService aufbewahrung;
    @Autowired private AuditLogRepository auditLogs;
    @Autowired private JdbcTemplate jdbc;
    @MockitoBean(name = "clock") private Clock clock;

    @BeforeEach
    void setzeFesteUhrUndLeereProtokoll() {
        when(clock.instant()).thenReturn(JETZT);
        jdbc.update("delete from audit_log");
    }

    @Test
    void loeschtEintraegeAelterAlsZwoelfMonateOhneWeitereAuditEintraegeZuErzeugen() {
        Instant stichtag = JETZT.atZone(ZoneOffset.UTC).minus(Period.ofMonths(12)).toInstant();
        AuditLog alt = eintrag(stichtag.minusSeconds(1));
        AuditLog aktuell = eintrag(stichtag.plusSeconds(1));
        auditLogs.saveAndFlush(alt);
        auditLogs.saveAndFlush(aktuell);

        assertThat(aufbewahrung.bereinigeAbgelaufeneEintraege()).isEqualTo(1);
        assertThat(auditLogs.findById(alt.getId())).isEmpty();
        assertThat(auditLogs.findById(aktuell.getId())).isPresent();
        assertThat(auditLogs.count()).isEqualTo(1);
    }

    private AuditLog eintrag(Instant zeitpunkt) {
        AuditLog eintrag = new AuditLog();
        eintrag.setZeitpunkt(zeitpunkt);
        eintrag.setAktion("ERSTELLT");
        eintrag.setBereich("TEST");
        eintrag.setZielId(UUID.randomUUID());
        eintrag.setZielTyp("Test");
        eintrag.setUmgebung("test");
        return eintrag;
    }
}
