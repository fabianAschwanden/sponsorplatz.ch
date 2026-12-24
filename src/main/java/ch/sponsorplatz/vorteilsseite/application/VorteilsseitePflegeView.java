package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.VorteilsseiteStatus;

import java.time.Instant;
import java.util.List;

public record VorteilsseitePflegeView(
        String vereinName,
        String partnerName,
        String kurzlink,
        VorteilsseiteStatus status,
        boolean partnerinMitNamen,
        String einloesenSchritte,
        Instant freigabeVereinAm,
        Instant freigabePartnerAm,
        boolean istPartner,
        List<VorteilPflegeView> vorteile) {

    public VorteilsseitePflegeView {
        vorteile = List.copyOf(vorteile);
    }
}
