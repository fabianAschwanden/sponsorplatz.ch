package ch.sponsorplatz.lead.application;

import ch.sponsorplatz.lead.domain.LeadQuelle;
import ch.sponsorplatz.lead.domain.Lead;
import ch.sponsorplatz.lead.domain.LeadStatus;
import ch.sponsorplatz.lead.domain.LeadStatusAenderung;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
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

class LeadServiceTest {

    private static final UUID ORGANISATION_ID = UUID.randomUUID();

    private LeadAblage ablage;
    private LeadOrganisationPort organisationen;
    private LeadProtokollPort protokoll;
    private LeadDrosselungPort drosselung;
    private LeadFunktionPort funktion;
    private LeadWiderrufsTokenPort token;
    private LeadZeitPort zeit;
    private LeadService service;

    @BeforeEach
    void setUp() {
        ablage = mock(LeadAblage.class);
        organisationen = mock(LeadOrganisationPort.class);
        protokoll = mock(LeadProtokollPort.class);
        drosselung = mock(LeadDrosselungPort.class);
        funktion = mock(LeadFunktionPort.class);
        token = mock(LeadWiderrufsTokenPort.class);
        zeit = mock(LeadZeitPort.class);
        when(funktion.istAktiv()).thenReturn(true);
        when(zeit.jetzt()).thenReturn(Instant.parse("2026-12-24T10:00:00Z"));
        service = new LeadService(ablage, organisationen, protokoll, drosselung, funktion, token, zeit);
    }

    @Test
    void erstelltKeinenKontaktOhneEinwilligung() {
        assertThatThrownBy(() -> service.legeKontaktAn(eingabe(), false, "Testwortlaut"))
                .isInstanceOf(IllegalArgumentException.class);
        verify(ablage, never()).speichere(org.mockito.ArgumentMatchers.any());
        verify(token, never()).erzeuge();
    }

    @Test
    void fremdeOrganisationErhaeltKeinenKontakt() {
        when(organisationen.findeIdNachSlug("beispielverein")).thenReturn(Optional.of(ORGANISATION_ID));
        when(organisationen.istDirektesMitglied("fremd@example.test", ORGANISATION_ID)).thenReturn(false);

        assertThatThrownBy(() -> service.findeFuerOrganisation("beispielverein", "fremd@example.test"))
                .isInstanceOf(LeadZugriffVerweigertException.class);
        verify(ablage, never()).findeFuerOrganisation(ORGANISATION_ID);
    }

    @Test
    void mitgliedErhaeltNurDieKontakteDerBesitzendenOrganisation() {
        var lead = new LeadUebersicht(UUID.randomUUID(), LeadQuelle.EMPFEHLUNG, "VEREIN", UUID.randomUUID(),
                "Beispiel", "Kontakt", null, "kontakt@example.test", Instant.EPOCH, LeadStatus.NEU, Instant.EPOCH);
        when(organisationen.findeIdNachSlug("beispielverein")).thenReturn(Optional.of(ORGANISATION_ID));
        when(organisationen.istDirektesMitglied("mitglied@example.test", ORGANISATION_ID)).thenReturn(true);
        when(ablage.findeFuerOrganisation(ORGANISATION_ID)).thenReturn(List.of(lead));

        assertThat(service.findeFuerOrganisation("beispielverein", "mitglied@example.test"))
                .containsExactly(lead);
    }

    @Test
    void besitzendeOrganisationKannStatusAendernUndProtokollieren() {
        UUID leadId = UUID.randomUUID();
        Instant geaendertAm = Instant.parse("2026-12-24T10:00:00Z");
        when(organisationen.findeIdNachSlug("beispielverein")).thenReturn(Optional.of(ORGANISATION_ID));
        when(organisationen.istMitgliedMitBearbeitungsrecht("editor@example.test", ORGANISATION_ID))
                .thenReturn(true);
        when(ablage.findeUndSperreStatus(ORGANISATION_ID, leadId))
                .thenReturn(Optional.of(new LeadStatusAenderung(LeadStatus.NEU, Instant.EPOCH)));

        service.aktualisiereStatus("beispielverein", "editor@example.test", leadId, LeadStatus.BERATUNG);

        verify(ablage).speichereStatus(
                leadId, new LeadStatusAenderung(LeadStatus.BERATUNG, geaendertAm));
        verify(protokoll).kontaktStatusGeaendert(leadId);
    }

    @Test
    void mitgliedOhneBearbeitungsrechtErhaelt404UndKeinKontaktWirdGelesen() {
        UUID leadId = UUID.randomUUID();
        when(organisationen.findeIdNachSlug("beispielverein")).thenReturn(Optional.of(ORGANISATION_ID));
        when(organisationen.istMitgliedMitBearbeitungsrecht("viewer@example.test", ORGANISATION_ID))
                .thenReturn(false);

        assertThatThrownBy(() ->
                service.aktualisiereStatus("beispielverein", "viewer@example.test", leadId, LeadStatus.BERATUNG))
                .isInstanceOf(LeadNichtGefundenException.class);
        verify(ablage, never()).findeUndSperreStatus(ORGANISATION_ID, leadId);
    }

    @Test
    void abgeschalteteFunktionVerhindertErstellung() {
        when(funktion.istAktiv()).thenReturn(false);

        assertThatThrownBy(() -> service.legeKontaktAn(eingabe(), true, "Testwortlaut"))
                .isInstanceOf(LeadFunktionDeaktiviertException.class);
        verify(ablage, never()).speichere(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void widerrufIstBeiAbgeschalteterKontaktfunktionMoeglich() {
        UUID leadId = UUID.randomUUID();
        UUID einwilligungId = UUID.randomUUID();
        when(funktion.istAktiv()).thenReturn(false);
        when(drosselung.erlaubeWiderruf("192.0.2.1")).thenReturn(true);
        when(token.hashe("test-token")).thenReturn("gehashter-token");
        when(ablage.findeUndSperreNachWiderrufsTokenHash("gehashter-token"))
                .thenReturn(Optional.of(new LeadWiderrufDaten(leadId, einwilligungId)));

        assertThat(service.widerrufe("test-token", "192.0.2.1")).isTrue();

        verify(ablage).loesche(new LeadWiderrufDaten(leadId, einwilligungId));
        verify(protokoll).kontaktWiderrufen(leadId);
        verify(funktion, never()).istAktiv();
    }

    @Test
    void widerrufBleibtAuchBeiAbgeschalteterKontaktfunktionGedrosselt() {
        when(funktion.istAktiv()).thenReturn(false);
        when(drosselung.erlaubeWiderruf("192.0.2.1")).thenReturn(false);

        assertThat(service.widerrufe("test-token", "192.0.2.1")).isFalse();

        verify(token, never()).hashe(org.mockito.ArgumentMatchers.anyString());
        verify(ablage, never()).findeUndSperreNachWiderrufsTokenHash(
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void speichertDenTatsaechlichAngezeigtenWortlautMitZeitpunkt() throws NoSuchAlgorithmException {
        String wortlaut = "Version 2: Weitergabe an die zuständige Agentur mit Vermerk des Vereins «Beispielverein».";
        String hash = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest("test-token".getBytes(StandardCharsets.UTF_8)));
        when(token.erzeuge()).thenReturn(new LeadWiderrufsToken("test-token", hash));
        when(ablage.speichere(any())).thenAnswer(aufruf -> ((Lead) aufruf.getArgument(0)).id());
        var lead = org.mockito.ArgumentCaptor.forClass(Lead.class);

        service.legeKontaktAn(eingabe(), true, wortlaut);

        verify(ablage).speichere(lead.capture());
        assertThat(lead.getValue().einwilligung().wortlaut()).isEqualTo(wortlaut);
        assertThat(lead.getValue().einwilligung().zeitpunkt())
                .isEqualTo(Instant.parse("2026-12-24T10:00:00Z"));
    }

    private static LeadEingabe eingabe() {
        return new LeadEingabe(ORGANISATION_ID, LeadQuelle.VORTEILSSEITE, "VEREIN", UUID.randomUUID(),
                "Beispiel", "Kontakt", null, "kontakt@example.test");
    }
}
