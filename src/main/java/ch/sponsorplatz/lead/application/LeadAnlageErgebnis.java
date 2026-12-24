package ch.sponsorplatz.lead.application;

import java.util.UUID;

public record LeadAnlageErgebnis(UUID leadId, String widerrufsToken) {

    @Override
    public String toString() {
        return "LeadAnlageErgebnis[leadId=" + leadId + "]";
    }
}
