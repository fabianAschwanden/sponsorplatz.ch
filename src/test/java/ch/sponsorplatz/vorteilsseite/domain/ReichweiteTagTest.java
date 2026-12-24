package ch.sponsorplatz.vorteilsseite.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class ReichweiteTagTest {

    @Test
    void ordnetAufrufeNachDerZuercherTagesgrenze() {
        assertThat(ReichweiteTag.aus(Instant.parse("2026-12-24T22:59:59Z")).wert())
                .isEqualTo(LocalDate.of(2026, 12, 24));
        assertThat(ReichweiteTag.aus(Instant.parse("2026-12-24T23:00:00Z")).wert())
                .isEqualTo(LocalDate.of(2026, 12, 25));
    }
}
