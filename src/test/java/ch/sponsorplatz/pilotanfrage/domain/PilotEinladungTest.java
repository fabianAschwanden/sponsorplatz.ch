package ch.sponsorplatz.pilotanfrage.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PilotEinladungTest {

    private static final Instant JETZT = Instant.parse("2026-12-01T10:00:00Z");

    @Test
    void tokenIstBisZumAblaufGueltigUndLaufendeEinladungEntferntEmailUndTokenHash() {
        PilotEinladung einladung = einladung();

        assertThat(einladung.istOffen(JETZT)).isTrue();
        assertThat(einladung.istOffen(einladung.gueltigBis())).isFalse();
        assertThat(einladung.laufeAb().email()).isNull();
        assertThat(einladung.laufeAb().tokenHash()).isNull();
        assertThat(einladung.laufeAb().status()).isEqualTo(PilotEinladungStatus.ABGELAUFEN);
    }

    @Test
    void angenommeneEinladungIstEinmaligUndEntferntEmailUndTokenHash() {
        PilotEinladung angenommen = einladung().akzeptiere(UUID.randomUUID(), JETZT);

        assertThat(angenommen.status()).isEqualTo(PilotEinladungStatus.ANGENOMMEN);
        assertThat(angenommen.email()).isNull();
        assertThat(angenommen.tokenHash()).isNull();
        assertThatThrownBy(() -> angenommen.akzeptiere(UUID.randomUUID(), JETZT))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void tageslimitBegrenztEinladungenJeSponsor() {
        assertThat(PilotEinladung.tageslimitErreicht(19, 20)).isFalse();
        assertThat(PilotEinladung.tageslimitErreicht(20, 20)).isTrue();
        assertThatThrownBy(() -> PilotEinladung.tageslimitErreicht(0, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private PilotEinladung einladung() {
        return new PilotEinladung(
                UUID.randomUUID(), UUID.randomUUID(), "Beispielverein", "kontakt@example.test", null,
                "hash", JETZT, JETZT.plusSeconds(60), PilotEinladungStatus.OFFEN, null);
    }
}
