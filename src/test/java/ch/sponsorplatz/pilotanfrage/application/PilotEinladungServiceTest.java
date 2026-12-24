package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotEinladung;
import ch.sponsorplatz.pilotanfrage.domain.PilotEinladungStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PilotEinladungServiceTest {

    private static final UUID SPONSOR_ID = UUID.randomUUID();
    private static final String EMAIL = "kontakt@example.test";
    private static final Instant JETZT = Instant.parse("2026-12-01T10:00:00Z");

    @Mock private PilotEinladungAblage ablage;
    @Mock private PilotEinladungSponsorPort sponsorPort;
    @Mock private PilotEinladungTokenPort tokenPort;
    @Mock private PilotEinladungEreignisPort ereignisPort;
    @Mock private PilotAnfrageEinladungPort anfrageEinladungPort;

    private PilotEinladungService service;

    @BeforeEach
    void setUp() {
        service = new PilotEinladungService(
                ablage, sponsorPort, tokenPort, ereignisPort, anfrageEinladungPort,
                Clock.fixed(JETZT, ZoneOffset.UTC), new PilotEinladungEinstellungen(20));
        lenient().when(sponsorPort.ladeGeprueftenMitEditrecht(SPONSOR_ID, "editor@example.test"))
                .thenReturn(new PilotEinladungSponsor(SPONSOR_ID, "Beispielsponsor"));
    }

    @Test
    void erstelltEineEinladungMitHashUndVerfallsdatumUndSendetMailNachCommitEvent() {
        when(ablage.sperreSponsorUndZaehleSeit(SPONSOR_ID, JETZT.truncatedTo(java.time.temporal.ChronoUnit.DAYS)))
                .thenReturn(0L);
        when(ablage.hatOffeneEinladung(SPONSOR_ID, EMAIL)).thenReturn(false);
        when(tokenPort.erzeuge()).thenReturn(new PilotEinladungToken("klartext", "hash"));

        service.erstelle(SPONSOR_ID, "editor@example.test",
                new PilotEinladungEingabe(" Beispielverein ", " Kontakt@Example.test ", "  Willkommen  "));

        ArgumentCaptor<PilotEinladung> captor = ArgumentCaptor.forClass(PilotEinladung.class);
        verify(ablage).speichere(captor.capture());
        assertThat(captor.getValue().email()).isEqualTo(EMAIL);
        assertThat(captor.getValue().vereinsName()).isEqualTo("Beispielverein");
        assertThat(captor.getValue().nachricht()).isEqualTo("Willkommen");
        assertThat(captor.getValue().tokenHash()).isEqualTo("hash");
        assertThat(captor.getValue().gueltigBis()).isEqualTo(JETZT.plusSeconds(30 * 24 * 60 * 60));
        verify(ereignisPort).publiziere(any(PilotEinladungMailEvent.class));
    }

    @Test
    void verhindertMehrereOffeneEinladungenAnDieselbeAdresse() {
        when(ablage.sperreSponsorUndZaehleSeit(SPONSOR_ID, JETZT.truncatedTo(java.time.temporal.ChronoUnit.DAYS)))
                .thenReturn(1L);
        when(ablage.hatOffeneEinladung(SPONSOR_ID, EMAIL)).thenReturn(true);

        assertThatThrownBy(() -> service.erstelle(SPONSOR_ID, "editor@example.test",
                new PilotEinladungEingabe("Beispielverein", EMAIL, null)))
                .isInstanceOf(PilotEinladungDoppeltException.class);
        verify(tokenPort, never()).erzeuge();
        verify(ablage, never()).speichere(any(PilotEinladung.class));
    }

    @Test
    void limitiertEinladungenJeSponsorUndTag() {
        when(ablage.sperreSponsorUndZaehleSeit(SPONSOR_ID, JETZT.truncatedTo(java.time.temporal.ChronoUnit.DAYS)))
                .thenReturn(20L);

        assertThatThrownBy(() -> service.erstelle(SPONSOR_ID, "editor@example.test",
                new PilotEinladungEingabe("Beispielverein", EMAIL, null)))
                .isInstanceOf(PilotEinladungTageslimitException.class);
        verify(ablage, never()).hatOffeneEinladung(SPONSOR_ID, EMAIL);
        verify(tokenPort, never()).erzeuge();
    }

    @Test
    void nurGepruefteSponsorMitgliederMitEditrechtKoennenEinladen() {
        when(sponsorPort.ladeGeprueftenMitEditrecht(SPONSOR_ID, "viewer@example.test"))
                .thenThrow(new PilotEinladungZugriffVerweigertException());

        assertThatThrownBy(() -> service.erstelle(SPONSOR_ID, "viewer@example.test",
                new PilotEinladungEingabe("Beispielverein", EMAIL, null)))
                .isInstanceOf(PilotEinladungZugriffVerweigertException.class);
        verify(ablage, never()).sperreSponsorUndZaehleSeit(any(), any());
    }

    @Test
    void eingeladeneFormularansichtZeigtNurGueltigeEinladungen() {
        PilotEinladung einladung = new PilotEinladung(
                UUID.randomUUID(), SPONSOR_ID, "Beispielverein", EMAIL, null, "hash",
                JETZT, JETZT.plusSeconds(300), PilotEinladungStatus.OFFEN, null);
        when(anfrageEinladungPort.findeFuerToken("klartext", JETZT))
                .thenReturn(Optional.of(new PilotAnfrageEinladungBezug(
                        einladung.id(), SPONSOR_ID, "Beispielsponsor")));
        when(ablage.findeNachIdFuerUpdate(einladung.id())).thenReturn(Optional.of(einladung));

        PilotEinladungFormView view = service.ladeFormular("klartext");

        assertThat(view.gueltig()).isTrue();
        assertThat(view.email()).isEqualTo(EMAIL);
        assertThat(view.sponsorName()).isEqualTo("Beispielsponsor");
    }
}
