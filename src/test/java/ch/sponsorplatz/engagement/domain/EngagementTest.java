package ch.sponsorplatz.engagement.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EngagementTest {

    @Test
    void verlangtVereinSponsorUndPaket() {
        assertThatThrownBy(() -> engagement(null, UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), null, null, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> engagement(UUID.randomUUID(), null, UUID.randomUUID(),
                UUID.randomUUID(), null, null, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> engagement(UUID.randomUUID(), UUID.randomUUID(), null,
                UUID.randomUUID(), null, null, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> engagement(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                null, null, null, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void laufzeitendeDarfNichtVorDemBeginnLiegen() {
        assertThatThrownBy(() -> engagement(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), LocalDate.of(2026, 8, 2), LocalDate.of(2026, 8, 1), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void betragDarfNichtNegativSein() {
        assertThatThrownBy(() -> engagement(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), null, null, new BigDecimal("-0.01")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private Engagement engagement(UUID id, UUID vereinId, UUID sponsorId, UUID paketId,
                                  LocalDate laufzeitVon, LocalDate laufzeitBis, BigDecimal betrag) {
        Instant jetzt = Instant.parse("2026-01-01T00:00:00Z");
        return new Engagement(id, UUID.randomUUID(), vereinId, sponsorId, paketId,
                laufzeitVon, laufzeitBis, betrag, EngagementStatus.ZUGESAGT,
                false, jetzt, jetzt, List.of());
    }
}
