package ch.sponsorplatz.organisation;

import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageBereich;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VereinsprofilDatenTest {

    @Test
    void sportartListeEntsprichtDerPilotBereichsliste() {
        assertThat(Arrays.stream(VereinsSportart.values()).map(Enum::name))
                .containsExactlyElementsOf(Arrays.stream(PilotAnfrageBereich.values()).map(Enum::name).toList());
        assertThat(VereinsSportart.values()).containsExactly(
                VereinsSportart.BALLSPORT,
                VereinsSportart.TURNEN_GYMNASTIK,
                VereinsSportart.LAUFEN_LEICHTATHLETIK,
                VereinsSportart.VELO_BIKE,
                VereinsSportart.WASSERSPORT,
                VereinsSportart.WINTERSPORT,
                VereinsSportart.KAMPFSPORT,
                VereinsSportart.TANZ,
                VereinsSportart.FITNESS_BEWEGUNG,
                VereinsSportart.GESUNDHEIT_PRAEVENTION,
                VereinsSportart.ANDERES);
        assertThat(VereinsSportart.values())
                .allSatisfy(sportart -> assertThat(new VereinsprofilDaten(sportart, null).sportart())
                        .isEqualTo(sportart));
    }

    @Test
    void mitgliederzahlIstOptionalUndMussPositivSein() {
        assertThat(new VereinsprofilDaten(VereinsSportart.BALLSPORT, null).mitgliederzahl()).isNull();
        assertThat(new VereinsprofilDaten(VereinsSportart.BALLSPORT, 1).mitgliederzahl()).isEqualTo(1);
        assertThatThrownBy(() -> new VereinsprofilDaten(VereinsSportart.BALLSPORT, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new VereinsprofilDaten(VereinsSportart.BALLSPORT, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
