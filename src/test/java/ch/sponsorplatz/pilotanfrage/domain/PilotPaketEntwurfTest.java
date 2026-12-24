package ch.sponsorplatz.pilotanfrage.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PilotPaketEntwurfTest {

    @Test
    void uebernahmeUndVerwerfenBehaltenDenEntwurfNachvollziehbar() {
        Instant erstelltAm = Instant.parse("2026-12-01T10:00:00Z");
        Instant geaendertAm = erstelltAm.plusSeconds(60);
        PilotPaketEntwurf entwurf = PilotPaketEntwurf.bereit(
                UUID.randomUUID(), UUID.randomUUID(), "Beispielpaket", "stand, trikot", erstelltAm);

        PilotPaketEntwurf uebernommen = entwurf.uebernehmen(geaendertAm);
        PilotPaketEntwurf verworfen = entwurf.verwerfen(geaendertAm);

        assertThat(entwurf.status()).isEqualTo(PilotPaketEntwurfStatus.BEREIT);
        assertThat(uebernommen.status()).isEqualTo(PilotPaketEntwurfStatus.UEBERNOMMEN);
        assertThat(uebernommen.uebernommenAm()).isEqualTo(geaendertAm);
        assertThat(uebernommen.pilotAnfrageId()).isEqualTo(entwurf.pilotAnfrageId());
        assertThat(verworfen.status()).isEqualTo(PilotPaketEntwurfStatus.VERWORFEN);
        assertThat(verworfen.verworfenAm()).isEqualTo(geaendertAm);
    }

    @Test
    void bereitsEntschiedenerEntwurfKannNichtErneutUebernommenOderVerworfenWerden() {
        PilotPaketEntwurf entwurf = PilotPaketEntwurf.bereit(
                UUID.randomUUID(), UUID.randomUUID(), "Beispielpaket", null, Instant.now())
                .uebernehmen(Instant.now());

        assertThatThrownBy(() -> entwurf.uebernehmen(Instant.now()))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> entwurf.verwerfen(Instant.now()))
                .isInstanceOf(IllegalStateException.class);
    }
}
