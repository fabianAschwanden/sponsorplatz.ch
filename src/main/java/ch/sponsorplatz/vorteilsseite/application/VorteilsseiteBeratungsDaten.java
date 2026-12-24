package ch.sponsorplatz.vorteilsseite.application;

import java.util.UUID;

public record VorteilsseiteBeratungsDaten(
        UUID vorteilsseiteId,
        UUID partnerId,
        String partnerSlug,
        String vereinName) {
}
