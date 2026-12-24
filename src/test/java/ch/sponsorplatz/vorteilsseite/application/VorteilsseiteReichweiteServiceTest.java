package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.Kurzlink;
import ch.sponsorplatz.vorteilsseite.domain.ReichweiteArt;
import ch.sponsorplatz.vorteilsseite.domain.Vorteilsseite;
import ch.sponsorplatz.vorteilsseite.domain.VorteilsseiteStatus;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VorteilsseiteReichweiteServiceTest {

    private static final String KURZLINK = "abc23456";
    private static final Instant JETZT = Instant.parse("2026-12-24T23:00:00Z");
    private static final Clock CLOCK = Clock.fixed(JETZT, ZoneOffset.UTC);

    private final VorteilsseiteDaten daten = neueDaten();
    private final VorteilsseiteAblage ablage = mock(VorteilsseiteAblage.class);
    private final VorteilsseiteRechtePort rechte = mock(VorteilsseiteRechtePort.class);
    private final VorteilsseiteReichweitePort reichweite = mock(VorteilsseiteReichweitePort.class);
    private final VorteilsseiteReichweiteService service =
            new VorteilsseiteReichweiteService(ablage, rechte, reichweite, CLOCK);

    @Test
    void zaehltQrUndBeratungsanfragenOhnePersonenbezugUndIgnoriertBots() {
        when(ablage.findeNachKurzlink(KURZLINK)).thenReturn(Optional.of(daten));

        service.erfasseAufruf(KURZLINK, "1", "Mozilla/5.0");
        service.erfasseAufruf(KURZLINK, null, "Googlebot/2.1");
        service.erfasseBeratungsanfrage(KURZLINK, "Mozilla/5.0");
        service.erfasseBeratungsanfrage(KURZLINK, "curl/8.0");

        verify(reichweite).zaehle(
                daten.seite().id(), LocalDate.of(2026, 12, 25), ReichweiteArt.AUFRUF_QR);
        verify(reichweite).zaehle(
                daten.seite().id(), LocalDate.of(2026, 12, 25), ReichweiteArt.BERATUNGSANFRAGE);
        verify(reichweite, never()).zaehle(
                daten.seite().id(), LocalDate.of(2026, 12, 25), ReichweiteArt.AUFRUF);
    }

    @Test
    void vereinUndPartnerErhaltenDieselbeUebersichtFuerDieLetztenDreissigTage() {
        when(ablage.findeNachKurzlink(KURZLINK)).thenReturn(Optional.of(daten));
        when(rechte.kannOrganisationBearbeiten(any())).thenReturn(true);
        when(reichweite.findeFuerSeiteZwischen(
                daten.seite().id(), LocalDate.of(2026, 11, 26), LocalDate.of(2026, 12, 25)))
                .thenReturn(List.of(
                        new VorteilsseiteReichweiteEintrag(
                                LocalDate.of(2026, 12, 25), ReichweiteArt.AUFRUF, 4),
                        new VorteilsseiteReichweiteEintrag(
                                LocalDate.of(2026, 12, 25), ReichweiteArt.AUFRUF_QR, 2),
                        new VorteilsseiteReichweiteEintrag(
                                LocalDate.of(2026, 12, 25), ReichweiteArt.BERATUNGSANFRAGE, 1)));

        VorteilsseiteReichweiteView vereinsansicht =
                service.findeUebersicht("verein-muster", KURZLINK);
        VorteilsseiteReichweiteView partneransicht =
                service.findeUebersicht("partner-muster", KURZLINK);

        assertThat(vereinsansicht).isEqualTo(partneransicht);
        assertThat(vereinsansicht.tage()).hasSize(30);
        assertThat(vereinsansicht.tage().getLast())
                .isEqualTo(new VorteilsseiteReichweiteView.TagView("25.12.2026", 4, 2, 1));
        assertThat(vereinsansicht.tage().getFirst())
                .isEqualTo(new VorteilsseiteReichweiteView.TagView("26.11.2026", 0, 0, 0));
    }

    @Test
    void fremdeOrganisationErhaeltKeineUebersicht() {
        when(ablage.findeNachKurzlink(KURZLINK)).thenReturn(Optional.of(daten));

        assertThatThrownBy(() -> service.findeUebersicht("fremde-organisation", KURZLINK))
                .isInstanceOf(VorteilsseiteNichtGefundenException.class);
    }

    private static VorteilsseiteDaten neueDaten() {
        UUID vereinId = UUID.randomUUID();
        UUID partnerId = UUID.randomUUID();
        Vorteilsseite seite = new Vorteilsseite(
                UUID.randomUUID(),
                vereinId,
                partnerId,
                new Kurzlink(KURZLINK),
                false,
                VorteilsseiteStatus.FREIGEGEBEN,
                JETZT,
                JETZT,
                null,
                List.of());
        return new VorteilsseiteDaten(
                seite, "Beispielverein", "verein-muster", true,
                "Beispielagentur", "partner-muster", true);
    }
}
