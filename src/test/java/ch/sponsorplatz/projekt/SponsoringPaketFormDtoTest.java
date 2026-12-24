package ch.sponsorplatz.projekt;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SponsoringPaketFormDtoTest {

    @Test
    void uebernimmtNameUndBekannteCodesAusProbepaketEntwurf() {
        UUID entwurfId = UUID.randomUUID();

        SponsoringPaketFormDto form = SponsoringPaketFormDto.von(
                new PaketEntwurfView(entwurfId, "Beispielpaket", "stand, trikot, unbekannt"));

        assertThat(form.getEntwurfId()).isEqualTo(entwurfId);
        assertThat(form.getName()).isEqualTo("Beispielpaket");
        assertThat(form.getGegenleistungenListe()).extracting(
                SponsoringPaketFormDto.GegenleistungFormDto::getTypCode)
                .containsExactly("stand", "trikot");
        assertThat(form.getGegenleistungenListe()).allSatisfy(gegenleistung -> {
            assertThat(gegenleistung.getReichweitePersonen()).isNull();
            assertThat(gegenleistung.getVerfuegbarkeit()).isNull();
        });
    }
}
