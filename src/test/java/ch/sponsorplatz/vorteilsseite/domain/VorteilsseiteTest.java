package ch.sponsorplatz.vorteilsseite.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VorteilsseiteTest {

    @Test
    void partnerinNameNurMitSeiteneinstellungUndBeidenFreigaben() {
        Instant freigabe = Instant.parse("2026-12-24T08:00:00Z");
        Vorteilsseite mitNamen = seite(true, freigabe, freigabe);
        Vorteilsseite neutral = seite(false, freigabe, freigabe);
        Vorteilsseite ohnePartnerFreigabe = seite(true, freigabe, null);

        assertThat(mitNamen.darfPartnerinMitNamenNennen()).isTrue();
        assertThat(neutral.darfPartnerinMitNamenNennen()).isFalse();
        assertThat(ohnePartnerFreigabe.darfPartnerinMitNamenNennen()).isFalse();
    }

    @Test
    void freigegebeneSeiteBrauchtBeideFreigaben() {
        assertThatThrownBy(() -> new Vorteilsseite(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), new Kurzlink("abc23456"),
                false, VorteilsseiteStatus.FREIGEGEBEN, null, null, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private Vorteilsseite seite(boolean partnerinMitNamen, Instant verein, Instant partner) {
        return new Vorteilsseite(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), new Kurzlink("abc23456"),
                partnerinMitNamen, VorteilsseiteStatus.ENTWURF, verein, partner, null, List.of());
    }
}
