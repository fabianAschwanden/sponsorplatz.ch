package ch.sponsorplatz.engagement.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EngagementBeteiligungTest {

    @Test
    void einladungKannZugesagtOderAbgelehntWerden() {
        EngagementBeteiligung eingeladen = eingeladen();
        Instant entscheid = Instant.parse("2026-12-25T10:00:00Z");

        assertThat(eingeladen.zusagen(entscheid).status()).isEqualTo(EngagementBeteiligungStatus.ZUGESAGT);
        assertThat(eingeladen.ablehnen(entscheid).status()).isEqualTo(EngagementBeteiligungStatus.ABGELEHNT);
        assertThat(eingeladen.status()).isEqualTo(EngagementBeteiligungStatus.ANGEFRAGT);
    }

    @Test
    void beantworteteEinladungKannNichtNochmalEntschiedenWerden() {
        EngagementBeteiligung zugesagt = eingeladen().zusagen(Instant.parse("2026-12-25T10:00:00Z"));

        assertThatThrownBy(() -> zugesagt.ablehnen(Instant.parse("2026-12-26T10:00:00Z")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void negativerBetragWirdAbgelehnt() {
        assertThatThrownBy(() -> new EngagementBeteiligung(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                EngagementBeteiligungStatus.ANGEFRAGT, new BigDecimal("-0.01"),
                Instant.parse("2026-12-25T10:00:00Z"), null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static EngagementBeteiligung eingeladen() {
        return new EngagementBeteiligung(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                EngagementBeteiligungStatus.ANGEFRAGT, new BigDecimal("125.00"),
                Instant.parse("2026-12-25T09:00:00Z"), null, List.of());
    }
}
