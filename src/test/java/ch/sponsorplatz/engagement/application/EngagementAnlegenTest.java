package ch.sponsorplatz.engagement.application;

import ch.sponsorplatz.engagement.domain.Engagement;
import ch.sponsorplatz.engagement.domain.EngagementGegenleistung;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EngagementAnlegenTest {

    @Mock private EngagementAblage ablage;
    @Mock private EngagementGegenleistungQuelle quelle;

    @Test
    void erstelltUnveroeffentlichtMitGegenleistungsSnapshot() {
        UUID anfrageId = UUID.randomUUID();
        UUID engagementId = UUID.randomUUID();
        EngagementEingabe eingabe = new EngagementEingabe(
                anfrageId, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30), new BigDecimal("25.50"));
        EngagementGegenleistung gegenleistung = new EngagementGegenleistung(
                "stand", true, 12, "Besuchende", "Am Anlass", 0);
        when(ablage.findeIdNachAnfrage(anfrageId)).thenReturn(Optional.empty());
        when(quelle.kopiereFuerPaket(eingabe.paketId())).thenReturn(List.of(gegenleistung));
        when(ablage.speichere(any(Engagement.class))).thenAnswer(invocation -> invocation.getArgument(0));
        EngagementAnlegen anlegen = new EngagementAnlegen(ablage, quelle,
                Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));

        anlegen.anlegen(eingabe);

        ArgumentCaptor<Engagement> gespeichertes = ArgumentCaptor.forClass(Engagement.class);
        verify(ablage).speichere(gespeichertes.capture());
        assertThat(gespeichertes.getValue().veroeffentlicht()).isFalse();
        assertThat(gespeichertes.getValue().gegenleistungen()).containsExactly(gegenleistung);
        assertThat(gespeichertes.getValue().laufzeitVon()).isEqualTo(eingabe.laufzeitVon());
        assertThat(gespeichertes.getValue().betragChf()).isEqualByComparingTo("25.50");
    }

    @Test
    void wiederholtesAnlegenZurAnfrageGibtDasselbeEngagementZurueck() {
        UUID anfrageId = UUID.randomUUID();
        UUID engagementId = UUID.randomUUID();
        EngagementEingabe eingabe = new EngagementEingabe(
                anfrageId, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), null, null, null);
        when(ablage.findeIdNachAnfrage(anfrageId)).thenReturn(Optional.of(engagementId));
        EngagementAnlegen anlegen = new EngagementAnlegen(ablage, quelle, Clock.systemUTC());

        assertThat(anlegen.anlegen(eingabe)).isEqualTo(engagementId);

        verify(quelle, never()).kopiereFuerPaket(any());
        verify(ablage, never()).speichere(any());
    }
}
