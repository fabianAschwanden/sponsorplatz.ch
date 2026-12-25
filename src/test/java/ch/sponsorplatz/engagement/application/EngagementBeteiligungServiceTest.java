package ch.sponsorplatz.engagement.application;

import ch.sponsorplatz.engagement.domain.Engagement;
import ch.sponsorplatz.engagement.domain.EngagementBeteiligung;
import ch.sponsorplatz.engagement.domain.EngagementBeteiligungStatus;
import ch.sponsorplatz.engagement.domain.EngagementGegenleistung;
import ch.sponsorplatz.engagement.domain.EngagementStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EngagementBeteiligungServiceTest {

    private final EngagementAblage engagements = mock(EngagementAblage.class);
    private final EngagementBeteiligungAblage beteiligungen = mock(EngagementBeteiligungAblage.class);
    private final EngagementBeteiligungSponsorPort sponsoren = mock(EngagementBeteiligungSponsorPort.class);
    private final EngagementBeteiligungRechtPort rechte = mock(EngagementBeteiligungRechtPort.class);
    private final EngagementBeteiligungKatalogPort katalog = mock(EngagementBeteiligungKatalogPort.class);
    private final EngagementBeteiligungEreignisPort ereignisse = mock(EngagementBeteiligungEreignisPort.class);
    private final UUID engagementId = UUID.randomUUID();
    private final UUID vereinId = UUID.randomUUID();
    private final UUID hauptSponsorId = UUID.randomUUID();
    private final UUID weitererSponsorId = UUID.randomUUID();
    private EngagementBeteiligungService service;

    @BeforeEach
    void setUp() {
        service = new EngagementBeteiligungService(
                engagements, beteiligungen, sponsoren, rechte, katalog, ereignisse,
                Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC));
        when(engagements.findeDomainNachId(engagementId))
                .thenReturn(Optional.of(engagement(engagementId, vereinId, hauptSponsorId)));
        when(rechte.kannBearbeiten("verein@example.test", vereinId)).thenReturn(true);
        when(beteiligungen.istSponsorBeteiligt(engagementId, weitererSponsorId)).thenReturn(false);
    }

    @Test
    void laedtNurGeprueftenSponsorMitKatalogsnapshotEin() {
        EngagementBeteiligungSponsor sponsor =
                new EngagementBeteiligungSponsor(weitererSponsorId, "Beispielsponsor", "beispielsponsor");
        EngagementGegenleistung snapshot =
                new EngagementGegenleistung("stand", true, 50, "Anlassgäste", "Ein Anlass", 0);
        when(sponsoren.findeGeprueftenSponsor(weitererSponsorId)).thenReturn(Optional.of(sponsor));
        when(katalog.kopiereAusKatalog(any())).thenReturn(List.of(snapshot));
        when(beteiligungen.speichere(any())).thenAnswer(invocation -> invocation.getArgument(0));

        UUID beteiligungId = service.ladeEin(
                engagementId, vereinId, "verein@example.test",
                new EngagementBeteiligungEingabe(
                        weitererSponsorId, new BigDecimal("75.00"),
                        List.of(new EngagementBeteiligungGegenleistungEingabe(
                                "stand", 50, "Anlassgäste", "Ein Anlass"))));

        verify(beteiligungen).speichere(org.mockito.ArgumentMatchers.argThat(beteiligung ->
                beteiligung.sponsorId().equals(weitererSponsorId)
                        && beteiligung.status() == EngagementBeteiligungStatus.ANGEFRAGT
                        && beteiligung.betragChf().compareTo(new BigDecimal("75.00")) == 0
                        && beteiligung.gegenleistungen().equals(List.of(snapshot))));
        verify(ereignisse).publiziere(any(EngagementBeteiligungBenachrichtigungsereignis.class));
        assertThat(beteiligungId).isNotNull();
    }

    @Test
    void nichtGepruefterSponsorKannNichtEingeladenWerden() {
        when(sponsoren.findeGeprueftenSponsor(weitererSponsorId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.ladeEin(
                engagementId, vereinId, "verein@example.test",
                new EngagementBeteiligungEingabe(weitererSponsorId, null, List.of())))
                .isInstanceOf(IllegalArgumentException.class);

        verify(beteiligungen, never()).speichere(any());
    }

    @Test
    void sponsorKannNurEinmalEingeladenWerden() {
        when(sponsoren.findeGeprueftenSponsor(weitererSponsorId))
                .thenReturn(Optional.of(new EngagementBeteiligungSponsor(
                        weitererSponsorId, "Beispielsponsor", "beispielsponsor")));
        when(beteiligungen.istSponsorBeteiligt(engagementId, weitererSponsorId)).thenReturn(true);

        assertThatThrownBy(() -> service.ladeEin(
                engagementId, vereinId, "verein@example.test",
                new EngagementBeteiligungEingabe(weitererSponsorId, null, List.of())))
                .isInstanceOf(IllegalStateException.class);

        verify(beteiligungen, never()).speichere(any());
    }

    @Test
    void nurVereinsbearbeitendeKoennenEinladen() {
        when(rechte.kannBearbeiten("viewer@example.test", vereinId)).thenReturn(false);

        assertThatThrownBy(() -> service.ladeEin(
                engagementId, vereinId, "viewer@example.test",
                new EngagementBeteiligungEingabe(weitererSponsorId, null, List.of())))
                .isInstanceOf(EngagementBeteiligungZugriffException.class);

        verify(sponsoren, never()).findeGeprueftenSponsor(any());
    }

    private static Engagement engagement(UUID id, UUID vereinId, UUID sponsorId) {
        Instant zeit = Instant.parse("2026-12-25T09:00:00Z");
        return new Engagement(
                id, UUID.randomUUID(), vereinId, sponsorId, UUID.randomUUID(),
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31),
                new BigDecimal("100.00"), EngagementStatus.ZUGESAGT, false, zeit, zeit, List.of());
    }
}
