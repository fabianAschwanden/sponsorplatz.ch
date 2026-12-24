package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageBereich;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import ch.sponsorplatz.pilotanfrage.domain.PilotPaketEntwurf;
import ch.sponsorplatz.pilotanfrage.domain.PilotPaketEntwurfStatus;
import ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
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

class PilotPaketEntwurfServiceTest {

    private static final Instant JETZT = Instant.parse("2026-12-01T10:00:00Z");

    private PilotPaketEntwurfAblage ablage;
    private PilotPaketEntwurfRechtePort rechte;
    private PilotPaketEntwurfService service;

    @BeforeEach
    void setUp() {
        ablage = mock(PilotPaketEntwurfAblage.class);
        rechte = mock(PilotPaketEntwurfRechtePort.class);
        service = new PilotPaketEntwurfService(
                ablage, rechte, Clock.fixed(JETZT, ZoneOffset.UTC));
    }

    @Test
    void legtNurFuerVereinsanfrageMitProbepaketEinenEntwurfAn() {
        UUID anfrageId = UUID.randomUUID();
        UUID organisationId = UUID.randomUUID();

        service.speichereBeiZusage(anfrageId, organisationId,
                anfrage(PilotAnfrageRolle.VEREIN, "Probepaket", "stand, trikot"), JETZT);
        service.speichereBeiZusage(anfrageId, organisationId,
                anfrage(PilotAnfrageRolle.VEREIN, "", ""), JETZT);
        service.speichereBeiZusage(anfrageId, organisationId,
                anfrage(PilotAnfrageRolle.SPONSOR, "Sponsor-Paket", "stand"), JETZT);

        verify(ablage).speichere(any(PilotPaketEntwurf.class));
        verify(ablage, never()).speichere(org.mockito.ArgumentMatchers.argThat(
                entwurf -> entwurf.paketname() == null && entwurf.gegenleistungen() == null));
    }

    @Test
    void zeigtEntwurfNurMitMitgliedschaftUndUebernahmeNurMitBearbeitungsrecht() {
        UUID organisationId = UUID.randomUUID();
        UUID entwurfId = UUID.randomUUID();
        String email = "verein@example.test";
        PilotPaketEntwurf entwurf = PilotPaketEntwurf.bereit(
                UUID.randomUUID(), organisationId, "Paket", "stand", JETZT);

        when(rechte.kannOrganisationSehen(email, organisationId)).thenReturn(true);
        when(ablage.findeBereiteFuerOrganisationen(List.of(organisationId))).thenReturn(List.of(entwurf));
        assertThat(service.findeBereiteFuerOrganisationen(List.of(organisationId), email))
                .extracting(PilotPaketEntwurfView::paketname)
                .containsExactly("Paket");

        when(rechte.kannOrganisationBearbeiten(email, organisationId)).thenReturn(false);
        assertThatThrownBy(() -> service.markiereUebernommen(organisationId, entwurfId, email))
                .isInstanceOf(PilotPaketEntwurfZugriffVerweigertException.class);
        verify(ablage, never()).findeNachIdOrganisationUndStatus(any(), any(), any());

        when(rechte.kannOrganisationBearbeiten(email, organisationId)).thenReturn(true);
        when(ablage.findeNachIdOrganisationUndStatus(
                entwurfId, organisationId, PilotPaketEntwurfStatus.BEREIT))
                .thenReturn(Optional.of(new PilotPaketEntwurf(
                        entwurfId, entwurf.pilotAnfrageId(), organisationId, "Paket", "stand",
                        PilotPaketEntwurfStatus.BEREIT, JETZT, null, null)));

        service.markiereUebernommen(organisationId, entwurfId, email);

        verify(ablage).speichere(org.mockito.ArgumentMatchers.argThat(
                gespeichert -> gespeichert.status() == PilotPaketEntwurfStatus.UEBERNOMMEN
                        && gespeichert.uebernommenAm().equals(JETZT)));
    }

    private static PilotAnfrage anfrage(PilotAnfrageRolle rolle, String paketname, String codes) {
        return new PilotAnfrage(
                rolle, "Beispielverein", rolle == PilotAnfrageRolle.VEREIN ? PilotAnfrageBereich.BALLSPORT : null,
                rolle == PilotAnfrageRolle.SPONSOR ? PilotSponsorArt.LOKALER_PARTNER : null,
                "8000", "Beispielort", "Beispiel", "Kontakt", "verein@example.test",
                paketname, codes, "", "", "", "", "", "", "", "", "", false, JETZT, JETZT);
    }
}
