package ch.sponsorplatz.lead.application;

public record LeadWiderrufsToken(String klartext, String hash) {

    @Override
    public String toString() {
        return "LeadWiderrufsToken[vorhanden=" + (klartext != null) + "]";
    }
}
