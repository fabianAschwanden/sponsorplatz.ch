package ch.sponsorplatz.engagement.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EngagementSchaufensterDienstTest {

    private final EngagementSchaufensterAblage ablage = mock(EngagementSchaufensterAblage.class);
    private final EngagementSchaufensterRegionPort regionen = mock(EngagementSchaufensterRegionPort.class);
    private final EngagementSchaufensterDienst dienst =
            new EngagementSchaufensterDienst(ablage, regionen);

    @BeforeEach
    void setUp() {
        when(regionen.findeFreigeschalteteRegion("beispiel"))
                .thenReturn(Optional.of(new EngagementSchaufensterRegion(
                        "Beispielregion", List.of(new EngagementSchaufensterPlzBereich(8000, 8999)))));
    }

    @Test
    void zeigtNurEngagementsInnerhalbDerFreigeschaltetenRegion() {
        EngagementSchaufensterDatensatz inRegion = engagement("8001");
        EngagementSchaufensterDatensatz ausserhalb = engagement("9000");
        when(ablage.findeFreigegebeneEngagements()).thenReturn(List.of(inRegion, ausserhalb));

        EngagementSchaufensterAnsicht ansicht = dienst.findeRegion("beispiel").orElseThrow();

        assertThat(ansicht.regionName()).isEqualTo("Beispielregion");
        assertThat(ansicht.engagements()).containsExactly(inRegion);
    }

    @Test
    void nichtFreigeschalteteRegionIstNichtErreichbar() {
        when(regionen.findeFreigeschalteteRegion("gesperrt")).thenReturn(Optional.empty());

        assertThat(dienst.findeRegion("gesperrt")).isEmpty();
        verify(ablage, never()).findeFreigegebeneEngagements();
    }

    @Test
    void akzeptiertTexteBis280Zeichen() {
        when(ablage.speichere(UUID.fromString("00000000-0000-4000-8000-000000000001"),
                true, "v".repeat(280), null, null)).thenReturn(true);

        assertThat(dienst.speichere(
                UUID.fromString("00000000-0000-4000-8000-000000000001"),
                true, "v".repeat(280), null, null)).isTrue();
    }

    @Test
    void lehntTexteUeber280ZeichenAb() {
        assertThatThrownBy(() -> dienst.speichere(
                UUID.randomUUID(), true, "v".repeat(281), null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("280");
        verify(ablage, never()).speichere(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyBoolean(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    private EngagementSchaufensterDatensatz engagement(String plz) {
        return new EngagementSchaufensterDatensatz(
                UUID.randomUUID(), "Beispielverein", "beispielverein", plz, true,
                List.of(new EngagementSchaufensterSponsor("Beispielsponsor", "sponsor", true)),
                "Vereinstext", "Sponsortext", "Mitgliedstext",
                LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31));
    }
}
