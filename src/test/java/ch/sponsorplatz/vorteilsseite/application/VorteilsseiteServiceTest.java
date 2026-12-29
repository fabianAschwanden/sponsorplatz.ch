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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VorteilsseiteServiceTest {

    private static final String KURZLINK = "abc23456";
    private static final Instant FREIGABE = Instant.parse("2026-12-24T08:00:00Z");
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-23T23:30:00Z"), ZoneOffset.UTC);

    private final VorteilsseiteAblage ablage = mock(VorteilsseiteAblage.class);
    private final VorteilsseiteRechtePort rechte = mock(VorteilsseiteRechtePort.class);
    private final VorteilsseiteVerbindungPort verbindungen = mock(VorteilsseiteVerbindungPort.class);
    private final VorteilsseiteProtokollPort protokoll = mock(VorteilsseiteProtokollPort.class);
    private final VorteilsseiteBasisAdressePort basisAdresse = () -> "https://public.example";
    private final VorteilsseiteQrCodePort qrCode = mock(VorteilsseiteQrCodePort.class);
    private final VorteilsseitePdfPort pdf = mock(VorteilsseitePdfPort.class);
    private final VorteilsseiteService service =
            new VorteilsseiteService(ablage, rechte, verbindungen, protokoll, basisAdresse, qrCode, pdf, CLOCK);

    @BeforeEach
    void baueAblage() {
        when(qrCode.erzeugeDataUrl(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn("data:image/png;base64,QR");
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
    void liefertEmpfaengernameUndIdNurNachFreigabeDerNamensnennungAusDerselbenSeite() {
        VorteilsseiteDaten seite = daten(
                VorteilsseiteStatus.FREIGEGEBEN, true, FREIGABE, FREIGABE, true, true);
        when(ablage.findeNachKurzlink(KURZLINK)).thenReturn(Optional.of(seite));

        VorteilsseiteBeratungsDaten beratungsDaten =
                service.findeOeffentlicheBeratungsDaten(KURZLINK).orElseThrow();

        assertThat(beratungsDaten.vorteilsseiteId()).isEqualTo(seite.seite().id());
        assertThat(beratungsDaten.vereinId()).isEqualTo(seite.seite().vereinId());
        assertThat(beratungsDaten.vereinName()).isEqualTo(seite.vereinName());
        assertThat(beratungsDaten.partnerId()).isEqualTo(seite.seite().partnerId());
        assertThat(beratungsDaten.partnerName()).isEqualTo(seite.partnerName());
    }

    @Test
    void stelltOhneFreigabeDerNamensnennungKeinKontaktformularBereit() {
        when(ablage.findeNachKurzlink(KURZLINK)).thenReturn(Optional.of(daten(
                VorteilsseiteStatus.FREIGEGEBEN, false, FREIGABE, FREIGABE, true, true)));

        assertThat(service.findeOeffentlicheSeite(KURZLINK)).isPresent();
        assertThat(service.findeOeffentlicheBeratungsDaten(KURZLINK)).isEmpty();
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

    @Test
    void erstelltTeilenKitMitKonfigurierterAdresseUndPartnernamenNachFreigabe() {
        VorteilsseiteDaten seite = daten(
                VorteilsseiteStatus.FREIGEGEBEN, true, FREIGABE, FREIGABE, true, true);
        when(ablage.findeNachKurzlink(KURZLINK)).thenReturn(Optional.of(seite));
        when(rechte.kannOrganisationBearbeiten(seite.seite().vereinId())).thenReturn(true);

        VorteilsseiteTeilenKitView kit = service.teilenKit("verein-muster", KURZLINK);

        assertThat(kit.adresse()).isEqualTo("https://public.example/v/" + KURZLINK);
        verify(qrCode).erzeugeDataUrl("https://public.example/v/" + KURZLINK + "?q=1");
        assertThat(kit.vereinName()).isEqualTo("Beispielverein");
        assertThat(kit.partnerinAnzeige()).isEqualTo("Muster Partnerin");
        assertThat(kit.linkBeschreibung()).contains("Beispielverein", "Muster Partnerin", kit.adresse());
        assertThat(kit.chatText()).contains("Beispielverein", "Muster Partnerin", kit.adresse());
        assertThat(kit.mailText()).contains("Beispielverein", "Muster Partnerin", kit.adresse());
        assertThat(kit.mailtoAdresse())
                .startsWith("mailto:?subject=")
                .contains("%20", "%0A")
                .doesNotContain("+");
        assertThat(kit.adresse()).doesNotContain("?");
        assertThat(List.of(kit.linkBeschreibung(), kit.chatText(), kit.mailBetreff(),
                kit.mailText(), kit.mailtoAdresse()))
                .allSatisfy(text -> assertThat(text).doesNotContain("person@example.test", "Vorname Nachname"));
        assertThat(kit.nichtVerteilen()).isFalse();
    }

    @Test
    void kennzeichnetEntwurfUndVerwendetNeutralePartnerinOhneFreigabe() {
        VorteilsseiteDaten seite = daten(
                VorteilsseiteStatus.ENTWURF, true, null, null, true, true);
        when(ablage.findeNachKurzlink(KURZLINK)).thenReturn(Optional.of(seite));
        when(rechte.kannOrganisationBearbeiten(seite.seite().partnerId())).thenReturn(true);

        VorteilsseiteTeilenKitView kit = service.teilenKit("partner-muster", KURZLINK);

        assertThat(kit.nichtVerteilen()).isTrue();
        assertThat(kit.verteilHinweis()).contains("Noch nicht verteilen", "nicht freigegeben");
        assertThat(kit.partnerinAnzeige()).isEqualTo("Versicherungspartnerin");
        assertThat(kit.mailText()).contains("Beispielverein", "Versicherungspartnerin");
    }

    @Test
    void verweigertTeilenKitOhneBearbeitungsrecht() {
        VorteilsseiteDaten seite = daten(
                VorteilsseiteStatus.FREIGEGEBEN, false, FREIGABE, FREIGABE, true, true);
        when(ablage.findeNachKurzlink(KURZLINK)).thenReturn(Optional.of(seite));

        assertThatThrownBy(() -> service.teilenKit("verein-muster", KURZLINK))
                .isInstanceOf(VorteilsseiteZugriffVerweigertException.class);
    }

    @Test
    void legtSeiteNurFuerVerbundeneVereineAn() {
        UUID partnerId = UUID.randomUUID();
        UUID vereinId = UUID.randomUUID();
        UUID benutzerId = UUID.randomUUID();
        when(ablage.findeOrganisationNachSlug("partner-muster"))
                .thenReturn(Optional.of(new VorteilsseiteOrganisation(
                        partnerId, "partner-muster", "Partner", false)));
        when(rechte.kannOrganisationBearbeiten(partnerId)).thenReturn(true);
        when(verbindungen.istVerbunden(partnerId, vereinId)).thenReturn(true);

        String kurzlink = service.legeAn("partner-muster", vereinId, benutzerId);

        assertThat(kurzlink).matches("[a-hjkmnp-z2-9]{8}");
        verify(ablage).speichere(org.mockito.ArgumentMatchers.argThat(seite ->
                seite.vereinId().equals(vereinId)
                        && seite.partnerId().equals(partnerId)
                        && seite.status() == VorteilsseiteStatus.ENTWURF
                        && seite.freigabeVereinAm() == null
                        && seite.freigabePartnerAm() == null));
        verify(protokoll).protokolliere(
                org.mockito.ArgumentMatchers.eq(benutzerId),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.eq(VorteilsseiteProtokollAktion.SEITE_ANGELEGT));
    }

    @Test
    void legtKeineSeiteFuerNichtVerbundenenVereinAn() {
        UUID partnerId = UUID.randomUUID();
        UUID vereinId = UUID.randomUUID();
        when(ablage.findeOrganisationNachSlug("partner-muster"))
                .thenReturn(Optional.of(new VorteilsseiteOrganisation(
                        partnerId, "partner-muster", "Partner", false)));
        when(rechte.kannOrganisationBearbeiten(partnerId)).thenReturn(true);
        when(verbindungen.istVerbunden(partnerId, vereinId)).thenReturn(false);

        assertThatThrownBy(() -> service.legeAn("partner-muster", vereinId, UUID.randomUUID()))
                .isInstanceOf(VorteilsseiteZugriffVerweigertException.class);
        verify(ablage, never()).speichere(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void speichertBausteinAenderungOhneVereinsfreigabeUndProtokolliertDieId() {
        VorteilsseiteDaten daten = daten(
                VorteilsseiteStatus.FREIGEGEBEN, false, FREIGABE, FREIGABE, true, true);
        UUID partnerId = daten.seite().partnerId();
        UUID benutzerId = UUID.randomUUID();
        when(ablage.findeNachKurzlink(KURZLINK)).thenReturn(Optional.of(daten));
        when(rechte.kannOrganisationBearbeiten(partnerId)).thenReturn(true);

        UUID vorteilId = service.speichereVorteil(
                "partner-muster",
                KURZLINK,
                null,
                new VorteilsseiteVorteilDaten(
                        VorteilArt.AKTION,
                        "Neuer Vorteil",
                        "Beschreibung",
                        VorteilZielgruppe.ALLE,
                        "Bei der Partnerin",
                        "Anderswo",
                        null),
                benutzerId);

        verify(ablage).speichere(org.mockito.ArgumentMatchers.argThat(seite ->
                seite.status() == VorteilsseiteStatus.ENTWURF
                        && seite.freigabeVereinAm() == null
                        && seite.freigabePartnerAm().equals(FREIGABE)
                        && seite.vorteile().stream().anyMatch(vorteil -> vorteil.id().equals(vorteilId))));
        verify(protokoll).protokolliere(
                org.mockito.ArgumentMatchers.eq(benutzerId),
                org.mockito.ArgumentMatchers.eq(daten.seite().id()),
                org.mockito.ArgumentMatchers.eq(vorteilId),
                org.mockito.ArgumentMatchers.eq(VorteilsseiteProtokollAktion.VORTEIL_ANGELEGT));
    }

    @Test
    void vereinsfreigabeVeroeffentlichtErstNachPartnerfreigabe() {
        VorteilsseiteDaten daten = daten(
                VorteilsseiteStatus.ENTWURF, false, null, FREIGABE, true, true);
        UUID benutzerId = UUID.randomUUID();
        when(ablage.findeNachKurzlink(KURZLINK)).thenReturn(Optional.of(daten));
        when(rechte.kannOrganisationBearbeiten(daten.seite().vereinId())).thenReturn(true);

        service.erteileFreigabe("verein-muster", KURZLINK, benutzerId);

        verify(ablage).speichere(org.mockito.ArgumentMatchers.argThat(seite ->
                seite.status() == VorteilsseiteStatus.FREIGEGEBEN
                        && seite.freigabeVereinAm() != null
                        && seite.freigabePartnerAm().equals(FREIGABE)));
        verify(protokoll).protokolliere(
                org.mockito.ArgumentMatchers.eq(benutzerId),
                org.mockito.ArgumentMatchers.eq(daten.seite().id()),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.eq(VorteilsseiteProtokollAktion.FREIGABE_VEREIN_ERTEILT));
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
