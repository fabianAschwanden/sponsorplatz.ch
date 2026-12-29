package ch.sponsorplatz.vorteilsseite.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ch.sponsorplatz.shared.crypto.EinwilligungsKennung;

import java.util.Optional;
import java.util.UUID;
import java.util.Locale;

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
    private static final UUID VEREIN_ID = UUID.randomUUID();
    private static final UUID PARTNER_ID = UUID.randomUUID();
    private static final UUID ANDERE_PARTNER_ID = UUID.randomUUID();
    private static final UUID LEAD_ID = UUID.randomUUID();
    private static final String VEREIN = "Beispielverein";
    private static final String PARTNER = "Beispielpartnerin";
    private static final Locale SPRACHE = Locale.forLanguageTag("de-CH");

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
        when(wortlaut.einwilligungsWortlaut(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any(Locale.class)))
                .thenAnswer(aufruf -> "Version 3: Ich bin einverstanden, dass meine Angaben mit Vermerk des Vereins "
                        + "«" + aufruf.getArgument(0) + "» an «" + aufruf.getArgument(1) + "» weitergegeben werden.");
        service = new VorteilsseiteBeratungService(
                vorteilsseiten, drosselung, leads, ereignisse, wortlaut, EinwilligungsKennung::berechne);
        when(vorteilsseiten.findeOeffentlicheBeratungsDaten("abc23456"))
                .thenReturn(Optional.of(new VorteilsseiteBeratungsDaten(
                        SEITE_ID, VEREIN_ID, VEREIN, PARTNER_ID, PARTNER, "beispiel-partnerin")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Beispielagentur", "Beispielmarke"})
    void gueltigeAnfrageGehtAnEmpfaengerinUndSpeichertDenAngezeigtenWortlaut(String empfaengerin) {
        String slug = empfaengerin.toLowerCase(Locale.ROOT);
        when(vorteilsseiten.findeOeffentlicheBeratungsDaten("abc23456"))
                .thenReturn(Optional.of(new VorteilsseiteBeratungsDaten(
                        SEITE_ID, VEREIN_ID, VEREIN, PARTNER_ID, empfaengerin, slug)));
        var angezeigteEinwilligung = service.findeEinwilligungsAnzeige("abc23456", SPRACHE).orElseThrow();
        String wortlaut = "Version 3: Ich bin einverstanden, dass meine Angaben mit Vermerk des Vereins "
                + "«" + VEREIN + "» an «" + empfaengerin + "» weitergegeben werden.";
        assertThat(angezeigteEinwilligung.wortlaut()).isEqualTo(wortlaut);
        when(drosselung.erfasseEingabe("192.0.2.10")).thenReturn(true);
        assertThat(service.pruefeDrosselung("abc23456", "192.0.2.10")).isTrue();
        when(leads.legeKontaktAn(
                eq(PARTNER_ID), eq(SEITE_ID), eq("Mira"), eq("Muster"), isNull(), eq("mira@example.test"),
                eq(wortlaut)))
                .thenReturn(new VorteilsseiteBeratungsLeadErgebnis(LEAD_ID, "test-widerrufs-token"));

        var result = service.absenden(
                "abc23456", " Mira ", " Muster ", " ", " mira@example.test ", true,
                angezeigteEinwilligung.kennung(), SPRACHE);

        assertThat(result).contains(new VorteilsseiteBeratungsLeadErgebnis(LEAD_ID, "test-widerrufs-token"));
        verify(ereignisse).beratungEingegangen(new VorteilsseiteBeratungEreignis(
                LEAD_ID, PARTNER_ID, slug, VEREIN,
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
                "entwurf", "Mira", "Muster", "0791234567", null, true, "kennung", SPRACHE))
                .isInstanceOf(VorteilsseiteNichtGefundenException.class);

        verify(drosselung, never()).erfasseEingabe(any());
        verify(leads, never()).legeKontaktAn(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void geaenderteEmpfaengerinVerhindertKontaktUndBenachrichtigung() {
        var angezeigteEinwilligung = service.findeEinwilligungsAnzeige("abc23456", SPRACHE).orElseThrow();
        when(vorteilsseiten.findeOeffentlicheBeratungsDaten("abc23456"))
                .thenReturn(Optional.of(new VorteilsseiteBeratungsDaten(
                        SEITE_ID, VEREIN_ID, VEREIN, ANDERE_PARTNER_ID, "Andere Partnerin", "andere-partnerin")));

        assertThat(service.absenden(
                "abc23456", "Mira", "Muster", null, "mira@example.test", true,
                angezeigteEinwilligung.kennung(), SPRACHE)).isEmpty();

        verify(leads, never()).legeKontaktAn(any(), any(), any(), any(), any(), any(), any());
        verify(ereignisse, never()).beratungEingegangen(any());
    }

    @Test
    void fehlendeOderGefalschteKennungVerhindertKontaktUndBenachrichtigung() {
        for (String kennung : new String[]{null, "gefaelschte-kennung"}) {
            assertThat(service.absenden(
                    "abc23456", "Mira", "Muster", null, "mira@example.test", true,
                    kennung, SPRACHE)).isEmpty();
        }

        verify(leads, never()).legeKontaktAn(any(), any(), any(), any(), any(), any(), any());
        verify(ereignisse, never()).beratungEingegangen(any());
    }

    @Test
    void geaenderteSpracheVerhindertKontaktUndBenachrichtigung() {
        var angezeigteEinwilligung = service.findeEinwilligungsAnzeige("abc23456", SPRACHE).orElseThrow();

        assertThat(service.absenden(
                "abc23456", "Mira", "Muster", null, "mira@example.test", true,
                angezeigteEinwilligung.kennung(), Locale.ENGLISH)).isEmpty();

        verify(leads, never()).legeKontaktAn(any(), any(), any(), any(), any(), any(), any());
        verify(ereignisse, never()).beratungEingegangen(any());
    }

    @Test
    void fehlendeEinwilligungVerhindertDieAnlage() {
        assertThatThrownBy(() -> service.absenden(
                "abc23456", "Mira", "Muster", "0791234567", null, false, "kennung", SPRACHE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Einwilligung");

        verify(drosselung, never()).erfasseEingabe(any());
        verify(leads, never()).legeKontaktAn(any(), any(), any(), any(), any(), any(), any());
    }
}
