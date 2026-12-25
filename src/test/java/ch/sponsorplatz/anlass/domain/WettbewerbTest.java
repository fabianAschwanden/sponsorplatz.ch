package ch.sponsorplatz.anlass.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class WettbewerbTest {

    @Test
    void ziehtNurEineTeilnahmeUndNurEinmal() {
        Losnummer erste = new Losnummer("000000000001");
        Losnummer zweite = new Losnummer("000000000002");
        Wettbewerb wettbewerb = new Wettbewerb(List.of(erste, zweite), null);

        assertThat(wettbewerb.zieheGewinnnummer(anzahl -> anzahl - 1)).isEqualTo(zweite);
        assertThatIllegalStateException().isThrownBy(() -> wettbewerb.zieheGewinnnummer(anzahl -> 0));
    }

    @Test
    void ohneTeilnahmenKannKeineNummerGezogenWerden() {
        Wettbewerb wettbewerb = new Wettbewerb(List.of(), null);

        assertThatIllegalStateException().isThrownBy(() -> wettbewerb.zieheGewinnnummer(anzahl -> 0));
    }
}
