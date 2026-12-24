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

    @Test
    void wirdErstNachBeidenFreigabenOeffentlich() {
        Instant zeitpunkt = Instant.parse("2026-12-24T08:00:00Z");
        Vorteilsseite seite = seite(false, null, null)
                .erteileFreigabe(true, zeitpunkt);

        assertThat(seite.status()).isEqualTo(VorteilsseiteStatus.ENTWURF);
        assertThat(seite.erteileFreigabe(false, zeitpunkt).status())
                .isEqualTo(VorteilsseiteStatus.FREIGEGEBEN);
    }

    @Test
    void zurueckgezogeneFreigabeSetztStatusAufEntwurf() {
        Instant zeitpunkt = Instant.parse("2026-12-24T08:00:00Z");
        Vorteilsseite seite = seite(false, zeitpunkt, zeitpunkt);

        Vorteilsseite entwurf = seite.zieheFreigabeZurueck(false);

        assertThat(entwurf.status()).isEqualTo(VorteilsseiteStatus.ENTWURF);
        assertThat(entwurf.freigabePartnerAm()).isNull();
        assertThat(entwurf.freigabeVereinAm()).isEqualTo(zeitpunkt);
    }

    @Test
    void inhaltlicheAenderungSetztVereinsfreigabeZurueck() {
        Instant zeitpunkt = Instant.parse("2026-12-24T08:00:00Z");
        Vorteilsseite freigegeben = seite(false, zeitpunkt, zeitpunkt);

        Vorteilsseite entwurf = freigegeben.mitInhalt(true, "Neuer Schritt", List.of());

        assertThat(entwurf.status()).isEqualTo(VorteilsseiteStatus.ENTWURF);
        assertThat(entwurf.freigabeVereinAm()).isNull();
        assertThat(entwurf.freigabePartnerAm()).isEqualTo(zeitpunkt);
        assertThat(entwurf.partnerinMitNamen()).isTrue();
    }

    private Vorteilsseite seite(boolean partnerinMitNamen, Instant verein, Instant partner) {
        return new Vorteilsseite(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), new Kurzlink("abc23456"),
                partnerinMitNamen, VorteilsseiteStatus.ENTWURF, verein, partner, null, List.of());
    }
}
