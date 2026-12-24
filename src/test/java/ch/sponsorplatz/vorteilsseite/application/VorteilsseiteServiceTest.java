package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.Kurzlink;
import ch.sponsorplatz.vorteilsseite.domain.Vorteil;
import ch.sponsorplatz.vorteilsseite.domain.VorteilArt;
import ch.sponsorplatz.vorteilsseite.domain.VorteilZielgruppe;
import ch.sponsorplatz.vorteilsseite.domain.Vorteilsseite;
import ch.sponsorplatz.vorteilsseite.domain.VorteilsseiteStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VorteilsseiteServiceTest {

    private static final String KURZLINK = "abc23456";
    private static final Instant FREIGABE = Instant.parse("2026-12-24T08:00:00Z");
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-23T23:30:00Z"), ZoneOffset.UTC);

    private final VorteilsseiteAblage ablage = mock(VorteilsseiteAblage.class);
    private final VorteilsseiteRechtePort rechte = mock(VorteilsseiteRechtePort.class);
    private final VorteilsseiteService service = new VorteilsseiteService(ablage, rechte, CLOCK);

    @BeforeEach
    void baueAblage() {
        when(ablage.findeNachKurzlink(KURZLINK)).thenReturn(Optional.of(daten(
                VorteilsseiteStatus.FREIGEGEBEN, true, FREIGABE, FREIGABE, true, true)));
    }

    @Test
    void zeigtNurGueltigeVorteileUndZaehltDieFuerAlleAmZuercherDatum() {
        VorteilsseiteDaten daten = daten(
                VorteilsseiteStatus.FREIGEGEBEN, false, FREIGABE, FREIGABE, true, true);
        when(ablage.findeNachKurzlink(KURZLINK)).thenReturn(Optional.of(daten));

        VorteilsseiteView view = service.findeOeffentlicheSeite(KURZLINK).orElseThrow();

        assertThat(view.vorteile()).extracting(VorteilView::titel)
                .containsExactly("Für alle", "Versicherte");
        assertThat(view.anzahlFuerAlle()).isEqualTo(1);
        assertThat(view.partnerinAnzeige()).isEqualTo("Versicherungspartnerin");
    }

    @Test
    void wandeltEinloesenSchritteInZeilenUmUndLaesstLeereSchritteWeg() {
        when(ablage.findeNachKurzlink(KURZLINK)).thenReturn(Optional.of(daten(
                VorteilsseiteStatus.FREIGEGEBEN, false, FREIGABE, FREIGABE, true, true,
                "  Erster Schritt  \r\n\r\nZweiter Schritt\n ")));

        assertThat(service.findeOeffentlicheSeite(KURZLINK).orElseThrow().einloesenSchritte())
                .containsExactly("Erster Schritt", "Zweiter Schritt");

        when(ablage.findeNachKurzlink(KURZLINK)).thenReturn(Optional.of(daten(
                VorteilsseiteStatus.FREIGEGEBEN, false, FREIGABE, FREIGABE, true, true, " \n ")));
        assertThat(service.findeOeffentlicheSeite(KURZLINK).orElseThrow().einloesenSchritte()).isEmpty();
    }

    @Test
    void nenntPartnerinNurBeiFreigabeUndEinstellung() {
        VorteilsseiteView view = service.findeOeffentlicheSeite(KURZLINK).orElseThrow();

        assertThat(view.partnerinAnzeige()).isEqualTo("Muster Partnerin");
    }

    @Test
    void unbekannteEntwuerfeUndNichtGepruefteOrganisationenSindNichtOeffentlich() {
        when(ablage.findeNachKurzlink(KURZLINK)).thenReturn(Optional.of(daten(
                VorteilsseiteStatus.ENTWURF, true, FREIGABE, null, true, true)));
        assertThat(service.findeOeffentlicheSeite(KURZLINK)).isEmpty();

        when(ablage.findeNachKurzlink(KURZLINK)).thenReturn(Optional.of(daten(
                VorteilsseiteStatus.FREIGEGEBEN, true, FREIGABE, FREIGABE, false, true)));
        assertThat(service.findeOeffentlicheSeite(KURZLINK)).isEmpty();

        when(ablage.findeNachKurzlink(KURZLINK)).thenReturn(Optional.empty());
        assertThat(service.findeOeffentlicheSeite(KURZLINK)).isEmpty();
    }

    @Test
    void zeigtVorschauNurFuerBearbeitungsberechtigteBeteiligte() {
        VorteilsseiteDaten daten = daten(
                VorteilsseiteStatus.ENTWURF, true, FREIGABE, null, false, false);
        when(ablage.findeNachKurzlink(KURZLINK)).thenReturn(Optional.of(daten));
        when(rechte.kannOrganisationBearbeiten(daten.seite().partnerId())).thenReturn(true);

        VorteilsseiteView vorschau = service.findeVorschau("partner-muster", KURZLINK).orElseThrow();

        assertThat(vorschau.vorschau()).isTrue();
        assertThat(vorschau.partnerinAnzeige()).isEqualTo("Versicherungspartnerin");
        assertThatThrownBy(() -> service.findeVorschau("verein-muster", KURZLINK))
                .isInstanceOf(VorteilsseiteZugriffVerweigertException.class);
    }

    private VorteilsseiteDaten daten(
            VorteilsseiteStatus status,
            boolean partnerinMitNamen,
            Instant freigabeVerein,
            Instant freigabePartner,
            boolean vereinSichtbar,
            boolean partnerSichtbar) {
        return daten(status, partnerinMitNamen, freigabeVerein, freigabePartner,
                vereinSichtbar, partnerSichtbar, "Schritte");
    }

    private VorteilsseiteDaten daten(
            VorteilsseiteStatus status,
            boolean partnerinMitNamen,
            Instant freigabeVerein,
            Instant freigabePartner,
            boolean vereinSichtbar,
            boolean partnerSichtbar,
            String einloesenSchritte) {
        UUID seiteId = UUID.randomUUID();
        UUID vereinId = UUID.randomUUID();
        UUID partnerId = UUID.randomUUID();
        List<Vorteil> vorteile = List.of(
                new Vorteil(UUID.randomUUID(), seiteId, VorteilArt.AKTION, "Abgelaufen",
                        "Text", VorteilZielgruppe.ALLE, "Bei", "Anderswo",
                        LocalDate.of(2026, 12, 23), 0),
                new Vorteil(UUID.randomUUID(), seiteId, VorteilArt.RAHMENVERTRAG, "Für alle",
                        "Konditionen nur als Text.", VorteilZielgruppe.ALLE, "Hinweis bei", "Hinweis anderswo",
                        LocalDate.of(2026, 12, 24), 1),
                new Vorteil(UUID.randomUUID(), seiteId, VorteilArt.ANLASS, "Versicherte",
                        "Text", VorteilZielgruppe.VERSICHERTE, "Hinweis bei", "Hinweis anderswo",
                        null, 2));
        Vorteilsseite seite = new Vorteilsseite(
                seiteId, vereinId, partnerId, new Kurzlink(KURZLINK), partnerinMitNamen,
                status, freigabeVerein, freigabePartner, einloesenSchritte, vorteile);
        return new VorteilsseiteDaten(
                seite, "Beispielverein", "verein-muster", vereinSichtbar,
                "Muster Partnerin", "partner-muster", partnerSichtbar);
    }
}
