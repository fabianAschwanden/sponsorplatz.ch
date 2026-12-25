package ch.sponsorplatz.engagement.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CockpitServiceTest {

    @Mock private CockpitAblage ablage;
    @Mock private CockpitLeadPort leadPort;
    @InjectMocks private CockpitService service;

    @Test
    void deaktivierteKontakteLassenBetragUndEngagementsUnberuehrt() {
        UUID sponsorId = UUID.randomUUID();
        UUID engagementId = UUID.randomUUID();
        when(ablage.findeEngagements(sponsorId))
                .thenReturn(List.of(new CockpitEngagement(engagementId, "Beispielverein", "Beispielpaket", null)));
        when(ablage.summiereBetrag(sponsorId)).thenReturn(Optional.empty());

        CockpitAnsicht cockpit = service.findeFuerSponsor(sponsorId, false);

        assertThat(cockpit.kontakteAktiv()).isFalse();
        assertThat(cockpit.zeilen()).singleElement().satisfies(zeile -> {
            assertThat(zeile.engagementId()).isEqualTo(engagementId);
            assertThat(zeile.betragChf()).isNull();
            assertThat(zeile.kontakte()).isZero();
        });
        assertThat(cockpit.summe().betragChf()).isNull();
        verify(ablage).summiereBetrag(sponsorId);
        verifyNoInteractions(leadPort);
    }

    @Test
    void bildetZeilenMitSqlAggregatenUndUnzugeordnetenKontakten() {
        UUID sponsorId = UUID.randomUUID();
        UUID engagementId = UUID.randomUUID();
        when(ablage.findeEngagements(sponsorId))
                .thenReturn(List.of(new CockpitEngagement(
                        engagementId, "Beispielverein", "Beispielpaket", new BigDecimal("120.00"))));
        when(ablage.summiereBetrag(sponsorId)).thenReturn(Optional.of(new BigDecimal("120.00")));
        when(leadPort.findeKontaktzahlen(sponsorId)).thenReturn(List.of(
                new CockpitKontaktzahlen(engagementId, 3, 1, 1),
                new CockpitKontaktzahlen(null, 1, 0, 1)));
        when(leadPort.summiereKontaktzahlen(sponsorId))
                .thenReturn(new CockpitKontaktzahlen(null, 3, 1, 1));

        CockpitAnsicht cockpit = service.findeFuerSponsor(sponsorId, true);

        assertThat(cockpit.zeilen()).hasSize(2);
        assertThat(cockpit.zeilen().get(0).kontakte()).isEqualTo(3);
        assertThat(cockpit.zeilen().get(1).ohneEngagement()).isTrue();
        assertThat(cockpit.summe()).isEqualTo(new CockpitSumme(new BigDecimal("120.00"), 3, 1, 1));
        verify(leadPort).summiereKontaktzahlen(sponsorId);
    }
}
