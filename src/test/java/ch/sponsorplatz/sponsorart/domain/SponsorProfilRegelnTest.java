package ch.sponsorplatz.sponsorart.domain;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SponsorProfilRegelnTest {

    @Test
    void bestehenderSponsorOhneArtBleibtGueltig() {
        assertThatCode(() -> SponsorProfilRegeln.validiere(
                UUID.randomUUID(), null, null, Set.of())).doesNotThrowAnyException();
    }

    @Test
    void agenturBrauchtMarkeUndMarktgebiet() {
        UUID agenturId = UUID.randomUUID();

        assertThatThrownBy(() -> SponsorProfilRegeln.validiere(
                agenturId, SponsorArt.AGENTUR, null, Set.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Marke");
        assertThatThrownBy(() -> SponsorProfilRegeln.validiere(
                agenturId, SponsorArt.AGENTUR, UUID.randomUUID(), Set.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Region");
    }

    @Test
    void markeKannNichtIhreEigeneAgenturSein() {
        UUID organisationId = UUID.randomUUID();

        assertThatThrownBy(() -> SponsorProfilRegeln.validiere(
                organisationId, SponsorArt.AGENTUR, organisationId, Set.of(UUID.randomUUID())))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("eigene Agentur");
    }

    @Test
    void agenturTeilnahmeIstAufAktiveProgrammeDerEigenenMarkeBegrenzt() {
        UUID markeId = UUID.randomUUID();

        assertThatCode(() -> SponsorProfilRegeln.pruefeProgrammTeilnahme(
                SponsorArt.AGENTUR, markeId, markeId, true)).doesNotThrowAnyException();
        assertThatThrownBy(() -> SponsorProfilRegeln.pruefeProgrammTeilnahme(
                SponsorArt.AGENTUR, markeId, UUID.randomUUID(), true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("eigenen Marke");
        assertThatThrownBy(() -> SponsorProfilRegeln.pruefeProgrammTeilnahme(
                SponsorArt.LOKALER_PARTNER, null, markeId, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("inaktiven");
    }
}
