package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageBereich;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageStatus;
import ch.sponsorplatz.region.application.StufenPruefung;
import ch.sponsorplatz.region.domain.Stufe;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PilotAnfrageVerwaltungServiceTest {

    private static final UUID ADMIN_ID = UUID.randomUUID();
    private static final UUID ANFRAGE_ID = UUID.randomUUID();

    @Mock private PilotAnfrageVerwaltungAblage ablage;
    @Mock private PilotAnfrageAdminRechtePort rechte;
    @Mock private PilotOrganisationZugangPort zugang;
    @Mock private PilotAnfrageProtokollPort protokoll;
    @Mock private PilotAnfrageVormerkMailPort vormerkMail;
    @Mock private PilotMarkeZugangPort markeZugang;
    @Mock private StufenPruefung stufenPruefung;

    private PilotAnfrageVerwaltungService service;

    @BeforeEach
    void setUp() {
        service = new PilotAnfrageVerwaltungService(
                ablage, rechte, zugang, protokoll, vormerkMail, markeZugang, stufenPruefung,
                Clock.fixed(Instant.parse("2026-12-01T10:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void regionOhneStufeEinsVormerktUndSendetMailStattOrganisationAnzulegen() {
        when(rechte.istPlattformAdmin(ADMIN_ID)).thenReturn(true);
        when(ablage.findeNachIdFuerUpdate(ANFRAGE_ID)).thenReturn(Optional.of(anfrage(PilotAnfrageStatus.NEU)));
        when(stufenPruefung.istFreigeschaltet(Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(false);

        assertThat(service.sageZu(ANFRAGE_ID, ADMIN_ID)).isFalse();

        verify(ablage).speichereEntscheid(ANFRAGE_ID, PilotAnfrageStatus.VORGEMERKT, null, null);
        verify(vormerkMail).publiziere(any());
        verify(zugang, never()).erstelleOrganisationUndLadeEin(any(), any(), any());
        verify(protokoll, never()).protokolliere(any(), any(), any());
    }

    @Test
    void zugabeErstelltZugangUndErneuteZusageWirdAbgewiesen() {
        when(rechte.istPlattformAdmin(ADMIN_ID)).thenReturn(true);
        when(ablage.findeNachIdFuerUpdate(ANFRAGE_ID))
                .thenReturn(Optional.of(anfrage(PilotAnfrageStatus.NEU)))
                .thenReturn(Optional.of(anfrage(PilotAnfrageStatus.ZUGESAGT)));
        when(stufenPruefung.istFreigeschaltet(Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(true);
        UUID organisationId = UUID.randomUUID();
        when(zugang.erstelleOrganisationUndLadeEin(
                any(PilotAnfrage.class), any(), any())).thenReturn(organisationId);

        assertThat(service.sageZu(ANFRAGE_ID, ADMIN_ID)).isTrue();
        verify(ablage).speichereEntscheid(
                ANFRAGE_ID, PilotAnfrageStatus.ZUGESAGT, null, organisationId);
        verify(protokoll).protokolliere(ADMIN_ID, ANFRAGE_ID, PilotAnfrageStatus.ZUGESAGT);

        assertThatThrownBy(() -> service.sageZu(ANFRAGE_ID, ADMIN_ID))
                .isInstanceOf(IllegalStateException.class);
        verify(zugang).erstelleOrganisationUndLadeEin(any(), any(), any());
    }

    @Test
    void nichtPlattformAdminKannKeineAnfragenVerwalten() {
        UUID anderePerson = UUID.randomUUID();
        when(rechte.istPlattformAdmin(anderePerson)).thenReturn(false);

        assertThatThrownBy(() -> service.findeAlle(anderePerson, null))
                .isInstanceOf(PilotAnfrageZugriffVerweigertException.class);
        verify(ablage, never()).findeAlle(any());
    }

    @Test
    void markeOhneZugangWirdAuchBeiFreigeschalteterRegionNichtZugesagt() {
        PilotAnfrage markenAnfrage = new PilotAnfrage(
                PilotAnfrageRolle.SPONSOR, "Beispielmarke", null,
                ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt.MARKE,
                "8000", "Beispielort", "Beispiel", "Kontakt", "kontakt@beispiel.test",
                "", "", "", "", "", "", "", "", "", "", "", false,
                Instant.parse("2026-12-01T10:00:00Z"), Instant.parse("2026-12-01T10:00:00Z"));
        when(rechte.istPlattformAdmin(ADMIN_ID)).thenReturn(true);
        when(ablage.findeNachIdFuerUpdate(ANFRAGE_ID)).thenReturn(Optional.of(
                new PilotAnfrageVerwaltungView(ANFRAGE_ID, markenAnfrage, PilotAnfrageStatus.VORGEMERKT, null, null)));
        when(stufenPruefung.istFreigeschaltet(Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(true);
        when(markeZugang.hatZugang(markenAnfrage)).thenReturn(false);

        assertThat(service.sageZu(ANFRAGE_ID, ADMIN_ID)).isFalse();

        verify(ablage).speichereEntscheid(ANFRAGE_ID, PilotAnfrageStatus.VORGEMERKT, null, null);
        verify(vormerkMail, never()).publiziere(any());
        verify(zugang, never()).erstelleOrganisationUndLadeEin(any(), any(), any());
    }

    private PilotAnfrageVerwaltungView anfrage(PilotAnfrageStatus status) {
        Instant jetzt = Instant.parse("2026-12-01T10:00:00Z");
        PilotAnfrage inhalt = new PilotAnfrage(
                PilotAnfrageRolle.VEREIN, "Beispielverein", PilotAnfrageBereich.BALLSPORT, null,
                "8000", "Beispielort", "Beispiel", "Kontakt", "kontakt@beispiel.test",
                "", "", "", "", "", "", "", "", "", "", "", false, jetzt, jetzt);
        return new PilotAnfrageVerwaltungView(ANFRAGE_ID, inhalt, status, null, null);
    }
}
