package ch.sponsorplatz.lead.application;

public interface LeadWiderrufsTokenPort {

    LeadWiderrufsToken erzeuge();

    String hashe(String token);
}
