package ch.sponsorplatz.vorteilsseite.application;

import java.util.UUID;

public record VorteilsseiteBeratungEreignis(
        UUID leadId,
        UUID partnerId,
        String partnerSlug,
        String vereinName,
        String email,
        String widerrufsToken) {

    @Override
    public String toString() {
        return "VorteilsseiteBeratungEreignis[leadId=" + leadId + ", partnerId=" + partnerId + "]";
    }
}
