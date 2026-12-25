package ch.sponsorplatz.engagement.application;

public record EngagementBeteiligungGegenleistungEingabe(
        String typCode,
        Integer reichweitePersonen,
        String reichweiteText,
        String verfuegbarkeit) {
}
