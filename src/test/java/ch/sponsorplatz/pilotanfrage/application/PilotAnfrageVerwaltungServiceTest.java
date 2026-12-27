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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PilotAnfrageVerwaltungServiceTest {

    private static final UUID ADMIN_ID = UUID.randomUUID();
    private static final UUID ANFRAGE_ID = UUID.randomUUID();
    private static final Instant JETZT = Instant.parse("2026-12-01T10:00:00Z");

    @Mock private PilotAnfrageVerwaltungAblage ablage;
    @Mock private PilotAnfrageAdminRechtePort rechte;
    @Mock private PilotOrganisationZugangPort zugang;
    @Mock private PilotAnfrageProtokollPort protokoll;
    @Mock private PilotAnfrageVormerkMailPort vormerkMail;
    @Mock private PilotMarkeZugangPort markeZugang;
    @Mock private PilotOrganisationDublettenPort organisationsDubletten;
    @Mock private PilotPaketEntwurfService paketEntwurf;
    @Mock private StufenPruefung stufenPruefung;

    private PilotAnfrageVerwaltungService service;

    @BeforeEach
    void setUp() {
        service = new PilotAnfrageVerwaltungService(
                ablage, rechte, zugang, protokoll, vormerkMail, markeZugang,
                organisationsDubletten, paketEntwurf, stufenPruefung,
                Clock.fixed(JETZT, ZoneOffset.UTC));
    }

    @Test
    void regionOhneStufeEinsVormerktUndSendetMailStattOrganisationAnzulegen() {
        when(rechte.istPlattformAdmin(ADMIN_ID)).thenReturn(true);
        when(ablage.findeNachIdFuerUpdate(ANFRAGE_ID)).thenReturn(Optional.of(anfrage(PilotAnfrageStatus.NEU)));
        when(stufenPruefung.istFreigeschaltet(Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(false);

        assertThat(service.sageZu(ANFRAGE_ID, ADMIN_ID, false))
                .isEqualTo(PilotAnfrageZusageErgebnis.VORGEMERKT);

        verify(ablage).speichereEntscheid(
                ANFRAGE_ID, PilotAnfrageStatus.VORGEMERKT, null, null, JETZT);
        verify(vormerkMail).publiziere(any());
        verify(zugang, never()).erstelleOrganisationUndLadeEin(any(), any(), any(), nullable(UUID.class));
        verify(protokoll, never()).protokolliere(any(), any(), any(), nullable(UUID.class), anyBoolean());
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
                any(PilotAnfrage.class), any(), any(), nullable(UUID.class))).thenReturn(organisationId);

        assertThat(service.sageZu(ANFRAGE_ID, ADMIN_ID, false))
                .isEqualTo(PilotAnfrageZusageErgebnis.ZUGESAGT);
        verify(ablage).speichereEntscheid(
                ANFRAGE_ID, PilotAnfrageStatus.ZUGESAGT, null, organisationId, JETZT);
        verify(protokoll).protokolliere(
                ADMIN_ID, ANFRAGE_ID, PilotAnfrageStatus.ZUGESAGT, organisationId, false);

        assertThatThrownBy(() -> service.sageZu(ANFRAGE_ID, ADMIN_ID, false))
                .isInstanceOf(IllegalStateException.class);
        verify(zugang).erstelleOrganisationUndLadeEin(any(), any(), any(), nullable(UUID.class));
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
        assertThat(service.sageZu(ANFRAGE_ID, ADMIN_ID, false))
                .isEqualTo(PilotAnfrageZusageErgebnis.VORGEMERKT);

        verify(ablage).speichereEntscheid(
                ANFRAGE_ID, PilotAnfrageStatus.VORGEMERKT, null, null, JETZT);
        verify(vormerkMail, never()).publiziere(any());
        verify(zugang, never()).erstelleOrganisationUndLadeEin(any(), any(), any(), nullable(UUID.class));
    }

    @Test
    void bestehendeMarkeMitMitgliedernWirdNichtZugeordnetUndAnfrageBleibtUnveraendert() {
        PilotAnfrage markenAnfrage = markenanfrage();
        when(rechte.istPlattformAdmin(ADMIN_ID)).thenReturn(true);
        when(ablage.findeNachIdFuerUpdate(ANFRAGE_ID)).thenReturn(Optional.of(
                new PilotAnfrageVerwaltungView(ANFRAGE_ID, markenAnfrage, PilotAnfrageStatus.NEU, null, null)));
        when(markeZugang.findeMarkeFuerUpdate("Beispielmarke")).thenReturn(Optional.of(
                new PilotMarkeZugangPort.PilotMarke(UUID.randomUUID(), "Beispielmarke", true, true, false)));

        assertThat(service.sageZu(ANFRAGE_ID, ADMIN_ID, true))
                .isEqualTo(PilotAnfrageZusageErgebnis.MARKE_HAT_MITGLIEDER);

        verify(ablage, never()).speichereEntscheid(any(), any(), any(), nullable(UUID.class), any());
        verify(zugang, never()).erstelleOrganisationUndLadeEin(any(), any(), any(), nullable(UUID.class));
        verify(protokoll, never()).protokolliere(any(), any(), any(), nullable(UUID.class), anyBoolean());
    }

    @Test
    void bestehendeMitgliedsloseMarkeBrauchtAusdruecklicheBestaetigung() {
        PilotAnfrage markenAnfrage = markenanfrage();
        UUID markeId = UUID.randomUUID();
        when(rechte.istPlattformAdmin(ADMIN_ID)).thenReturn(true);
        when(ablage.findeNachIdFuerUpdate(ANFRAGE_ID)).thenReturn(Optional.of(
                new PilotAnfrageVerwaltungView(ANFRAGE_ID, markenAnfrage, PilotAnfrageStatus.NEU, null, null)));
        when(markeZugang.findeMarkeFuerUpdate("Beispielmarke")).thenReturn(Optional.of(
                new PilotMarkeZugangPort.PilotMarke(markeId, "Beispielmarke", true, false, false)));

        assertThat(service.sageZu(ANFRAGE_ID, ADMIN_ID, false))
                .isEqualTo(PilotAnfrageZusageErgebnis.MARKENZUORDNUNG_BESTAETIGEN);

        verify(ablage, never()).speichereEntscheid(any(), any(), any(), nullable(UUID.class), any());
        verify(zugang, never()).erstelleOrganisationUndLadeEin(any(), any(), any(), nullable(UUID.class));
    }

    @Test
    void bestaetigteMitgliedsloseMarkeWirdAlsBestehendeOrganisationZugeordnet() {
        PilotAnfrage markenAnfrage = markenanfrage();
        UUID markeId = UUID.randomUUID();
        when(rechte.istPlattformAdmin(ADMIN_ID)).thenReturn(true);
        when(ablage.findeNachIdFuerUpdate(ANFRAGE_ID)).thenReturn(Optional.of(
                new PilotAnfrageVerwaltungView(ANFRAGE_ID, markenAnfrage, PilotAnfrageStatus.NEU, null, null)));
        when(markeZugang.findeMarkeFuerUpdate("Beispielmarke")).thenReturn(Optional.of(
                new PilotMarkeZugangPort.PilotMarke(markeId, "Beispielmarke", true, false, false)));
        when(stufenPruefung.istFreigeschaltet(Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(true);
        when(zugang.erstelleOrganisationUndLadeEin(
                any(PilotAnfrage.class), any(), any(), eq(markeId))).thenReturn(markeId);

        assertThat(service.sageZu(ANFRAGE_ID, ADMIN_ID, true))
                .isEqualTo(PilotAnfrageZusageErgebnis.ZUGESAGT);

        verify(zugang).erstelleOrganisationUndLadeEin(markenAnfrage, ADMIN_ID,
                Instant.parse("2026-12-01T10:00:00Z"), markeId);
        verify(ablage).speichereEntscheid(
                ANFRAGE_ID, PilotAnfrageStatus.ZUGESAGT, null, markeId, JETZT);
        verify(protokoll).protokolliere(
                ADMIN_ID, ANFRAGE_ID, PilotAnfrageStatus.ZUGESAGT, markeId, true);
    }

    @Test
    void verwaltungslisteZeigtPassendeBestehendeMarkeUndMitgliederstatus() {
        PilotAnfrage markenAnfrage = markenanfrage();
        UUID markeId = UUID.randomUUID();
        when(rechte.istPlattformAdmin(ADMIN_ID)).thenReturn(true);
        when(ablage.findeAlle(null)).thenReturn(List.of(
                new PilotAnfrageVerwaltungView(ANFRAGE_ID, markenAnfrage, PilotAnfrageStatus.NEU, null, null)));
        when(markeZugang.findeMarke("Beispielmarke")).thenReturn(Optional.of(
                new PilotMarkeZugangPort.PilotMarke(markeId, "Beispielmarke", true, false, false)));

        assertThat(service.findeAlle(ADMIN_ID, null)).singleElement().satisfies(view -> {
            assertThat(view.bestehendeMarkeName()).isEqualTo("Beispielmarke");
            assertThat(view.bestehendeMarkeHatMitglieder()).isFalse();
            assertThat(view.bestehendeMarkeHatOffeneEinladungen()).isFalse();
        });
    }

    @Test
    void verwaltungslistePrueftOrganisationsdublettenNurFuerOffeneAnfragen() {
        PilotAnfrage inhalt = anfrage(PilotAnfrageStatus.ZUGESAGT).anfrage();
        UUID organisationId = UUID.randomUUID();
        when(rechte.istPlattformAdmin(ADMIN_ID)).thenReturn(true);
        when(ablage.findeAlle(null)).thenReturn(List.of(new PilotAnfrageVerwaltungView(
                ANFRAGE_ID, inhalt, PilotAnfrageStatus.ZUGESAGT, null, organisationId)));

        assertThat(service.findeAlle(ADMIN_ID, null))
                .singleElement()
                .satisfies(view -> {
                    assertThat(view.organisationId()).isEqualTo(organisationId);
                    assertThat(view.bestehendeOrganisationName()).isNull();
                });
        verifyNoInteractions(organisationsDubletten);
    }

    @Test
    void gleicheOrganisationenBrauchenVorVormerkungEineBestaetigung() {
        when(rechte.istPlattformAdmin(ADMIN_ID)).thenReturn(true);
        when(ablage.findeNachIdFuerUpdate(ANFRAGE_ID))
                .thenReturn(Optional.of(anfrage(PilotAnfrageStatus.NEU)));
        when(organisationsDubletten.findeBestehendenOrganisationsnamen(
                "Beispielverein", "8000", PilotAnfrageRolle.VEREIN))
                .thenReturn(Optional.of("Beispielverein"));

        assertThat(service.sageZu(ANFRAGE_ID, ADMIN_ID, false))
                .isEqualTo(PilotAnfrageZusageErgebnis.GLEICHE_ORGANISATION_BESTAETIGEN);

        verify(ablage, never()).speichereEntscheid(any(), any(), any(), nullable(UUID.class), any());
        verify(stufenPruefung, never()).istFreigeschaltet(any(), any());
        verify(vormerkMail, never()).publiziere(any());
        verify(zugang, never()).erstelleOrganisationUndLadeEin(any(), any(), any(), nullable(UUID.class));
    }

    @Test
    void bestehendeMarkeMitOffenerEinladungWirdNichtZugeordnet() {
        PilotAnfrage markenAnfrage = markenanfrage();
        UUID markeId = UUID.randomUUID();
        when(rechte.istPlattformAdmin(ADMIN_ID)).thenReturn(true);
        when(ablage.findeNachIdFuerUpdate(ANFRAGE_ID)).thenReturn(Optional.of(
                new PilotAnfrageVerwaltungView(ANFRAGE_ID, markenAnfrage, PilotAnfrageStatus.NEU, null, null)));
        when(markeZugang.findeMarkeFuerUpdate("Beispielmarke")).thenReturn(Optional.of(
                new PilotMarkeZugangPort.PilotMarke(markeId, "Beispielmarke", true, false, true)));

        assertThat(service.sageZu(ANFRAGE_ID, ADMIN_ID, true))
                .isEqualTo(PilotAnfrageZusageErgebnis.MARKE_HAT_OFFENE_EINLADUNGEN);

        verify(ablage, never()).speichereEntscheid(any(), any(), any(), nullable(UUID.class), any());
        verify(zugang, never()).erstelleOrganisationUndLadeEin(any(), any(), any(), nullable(UUID.class));
        verify(protokoll, never()).protokolliere(any(), any(), any(), nullable(UUID.class), anyBoolean());
    }

    private PilotAnfrage markenanfrage() {
        Instant jetzt = Instant.parse("2026-12-01T10:00:00Z");
        return new PilotAnfrage(
                PilotAnfrageRolle.SPONSOR, "Beispielmarke", null,
                ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt.MARKE,
                "8000", "Beispielort", "Beispiel", "Kontakt", "kontakt@beispiel.test",
                "", "", "", "", "", "", "", "", "", "", "", false, jetzt, jetzt);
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
