package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.Kurzlink;
import ch.sponsorplatz.vorteilsseite.domain.Vorteil;
import ch.sponsorplatz.vorteilsseite.domain.VorteilArt;
import ch.sponsorplatz.vorteilsseite.domain.VorteilZielgruppe;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VorteilViewTest {

    @Test
    void anzeigeBewahrtHinweiseZielgruppeUndGueltigkeitsdatum() {
        UUID seiteId = UUID.randomUUID();
        UUID vorteilId = UUID.randomUUID();
        Vorteil vorteil = new Vorteil(
                vorteilId, seiteId, VorteilArt.RAHMENVERTRAG, "Beispielvorteil", "Konditionen als Text",
                VorteilZielgruppe.VERSICHERTE, "Hinweis bei", "Hinweis anderswo",
                LocalDate.of(2026, 12, 31), 0);
        Instant freigabe = Instant.parse("2026-12-24T08:00:00Z");
        Vorteilsseite seite = new Vorteilsseite(
                seiteId, UUID.randomUUID(), UUID.randomUUID(), new Kurzlink("abc23456"),
                false, VorteilsseiteStatus.FREIGEGEBEN, freigabe, freigabe, null, List.of(vorteil));
        VorteilsseiteAblage ablage = mock(VorteilsseiteAblage.class);
        when(ablage.findeNachKurzlink("abc23456")).thenReturn(Optional.of(new VorteilsseiteDaten(
                seite, "Beispielverein", "verein-muster", true,
                "Muster Partnerin", "partner-muster", true)));
        VorteilsseiteService service = new VorteilsseiteService(
                ablage, mock(VorteilsseiteRechtePort.class),
                mock(VorteilsseiteVerbindungPort.class),
                mock(VorteilsseiteProtokollPort.class),
                () -> "https://example.test",
                mock(VorteilsseiteQrCodePort.class),
                mock(VorteilsseitePdfPort.class),
                Clock.fixed(Instant.parse("2026-12-24T08:00:00Z"), ZoneOffset.UTC));

        VorteilView view = service.findeOeffentlicheSeite("abc23456").orElseThrow().vorteile().getFirst();

        assertThat(view.anker()).isEqualTo("vorteil-" + vorteilId);
        assertThat(view.art()).isEqualTo(VorteilArt.RAHMENVERTRAG);
        assertThat(view.zielgruppe()).isEqualTo(VorteilZielgruppe.VERSICHERTE);
        assertThat(view.hinweisPartnerin()).isEqualTo("Hinweis bei");
        assertThat(view.hinweisAnderswo()).isEqualTo("Hinweis anderswo");
        assertThat(view.gueltigBis()).isEqualTo(LocalDate.of(2026, 12, 31));
    }
}
