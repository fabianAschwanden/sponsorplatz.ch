package ch.sponsorplatz.vorteilsseite.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VorteilsseiteBeratungServiceTest {

    private static final UUID SEITE_ID = UUID.randomUUID();
    private static final UUID PARTNER_ID = UUID.randomUUID();
    private static final UUID LEAD_ID = UUID.randomUUID();
    private static final String VEREIN = "Beispielverein";
    private static final String EINWILLIGUNGSWORTLAUT =
            "Version 2: Ich bin einverstanden mit der Weitergabe an die zuständige Agentur "
                    + "mit Vermerk des Vereins «Beispielverein».";

    private VorteilsseiteService vorteilsseiten;
    private VorteilsseiteBeratungsDrosselungPort drosselung;
    private VorteilsseiteBeratungsLeadPort leads;
    private VorteilsseiteBeratungEreignisPort ereignisse;
    private VorteilsseiteBeratungsWortlautPort wortlaut;
    private VorteilsseiteBeratungService service;

    @BeforeEach
    void setUp() {
        vorteilsseiten = mock(VorteilsseiteService.class);
        drosselung = mock(VorteilsseiteBeratungsDrosselungPort.class);
        leads = mock(VorteilsseiteBeratungsLeadPort.class);
        ereignisse = mock(VorteilsseiteBeratungEreignisPort.class);
        wortlaut = mock(VorteilsseiteBeratungsWortlautPort.class);
        when(wortlaut.einwilligungsWortlaut(VEREIN)).thenReturn(EINWILLIGUNGSWORTLAUT);
        service = new VorteilsseiteBeratungService(vorteilsseiten, drosselung, leads, ereignisse, wortlaut);
        when(vorteilsseiten.findeOeffentlicheBeratungsDaten("abc23456"))
                .thenReturn(Optional.of(new VorteilsseiteBeratungsDaten(
                        SEITE_ID, PARTNER_ID, "beispiel-agentur", VEREIN)));
    }

    @Test
    void gueltigeAnfrageGehortDerPartnerinUndVerwendetDieEinwilligungMitVereinsvermerk() {
        when(drosselung.erfasseEingabe("192.0.2.10")).thenReturn(true);
        assertThat(service.pruefeDrosselung("abc23456", "192.0.2.10")).isTrue();
        when(leads.legeKontaktAn(
                eq(PARTNER_ID), eq(SEITE_ID), eq("Mira"), eq("Muster"), isNull(), eq("mira@example.test"),
                eq(EINWILLIGUNGSWORTLAUT)))
                .thenReturn(new VorteilsseiteBeratungsLeadErgebnis(LEAD_ID, "test-widerrufs-token"));

        var result = service.absenden(
                "abc23456", " Mira ", " Muster ", " ", " mira@example.test ", true);

        assertThat(result).isEqualTo(new VorteilsseiteBeratungsLeadErgebnis(LEAD_ID, "test-widerrufs-token"));
        verify(ereignisse).beratungEingegangen(new VorteilsseiteBeratungEreignis(
                LEAD_ID, PARTNER_ID, "beispiel-agentur", VEREIN,
                "mira@example.test", "test-widerrufs-token"));
    }

    @Test
    void abgelehnteDrosselungVerhindertDieVerarbeitung() {
        when(drosselung.erfasseEingabe("192.0.2.11")).thenReturn(false);

        assertThat(service.pruefeDrosselung("abc23456", "192.0.2.11")).isFalse();

        verify(leads, never()).legeKontaktAn(any(), any(), any(), any(), any(), any(), any());
        verify(ereignisse, never()).beratungEingegangen(any());
    }

    @Test
    void nichtOeffentlicheSeiteErreichtWederDrosselungNochLead() {
        when(vorteilsseiten.findeOeffentlicheBeratungsDaten("entwurf")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.absenden(
                "entwurf", "Mira", "Muster", "0791234567", null, true))
                .isInstanceOf(VorteilsseiteNichtGefundenException.class);

        verify(drosselung, never()).erfasseEingabe(any());
        verify(leads, never()).legeKontaktAn(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void fehlendeEinwilligungVerhindertDieAnlage() {
        assertThatThrownBy(() -> service.absenden(
                "abc23456", "Mira", "Muster", "0791234567", null, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Einwilligung");

        verify(drosselung, never()).erfasseEingabe(any());
        verify(leads, never()).legeKontaktAn(any(), any(), any(), any(), any(), any(), any());
    }
}
