package ch.sponsorplatz.vorteilsseite.application;

import java.util.UUID;

public record VorteilsseiteBeratungsDaten(
        UUID vorteilsseiteId,
        UUID vereinId,
        String vereinName,
        UUID partnerId,
        String partnerName,
        String partnerSlug) {
}
