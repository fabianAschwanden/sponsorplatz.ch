package ch.sponsorplatz.lead.application;

public class LeadNichtGefundenException extends RuntimeException {

    public LeadNichtGefundenException() {
        super("Kontakt nicht gefunden.");
    }
}
