package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.VorteilsseiteStatus;

import java.time.Instant;

public record VorteilsseiteUebersichtView(
        String vereinName,
        String partnerName,
        String kurzlink,
        VorteilsseiteStatus status,
        Instant freigabeVereinAm,
        Instant freigabePartnerAm,
        String vorschauAdresse) {
}
