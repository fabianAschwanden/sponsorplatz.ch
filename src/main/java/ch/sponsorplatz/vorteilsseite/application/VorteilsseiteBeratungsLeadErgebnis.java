package ch.sponsorplatz.vorteilsseite.application;

import java.util.UUID;

public record VorteilsseiteBeratungsLeadErgebnis(UUID leadId, String widerrufsToken) {

    @Override
    public String toString() {
        return "VorteilsseiteBeratungsLeadErgebnis[leadId=" + leadId + "]";
    }
}
