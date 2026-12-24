package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.Vorteilsseite;

public record VorteilsseiteDaten(
        Vorteilsseite seite,
        String vereinName,
        String vereinSlug,
        boolean vereinOeffentlichSichtbar,
        String partnerName,
        String partnerSlug,
        boolean partnerOeffentlichSichtbar) {
}
