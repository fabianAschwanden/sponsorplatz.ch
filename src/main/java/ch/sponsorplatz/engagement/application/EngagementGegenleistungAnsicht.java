package ch.sponsorplatz.engagement.application;

public record EngagementGegenleistungAnsicht(
        String typCode,
        boolean aktiv,
        Integer reichweitePersonen,
        String reichweiteText,
        String verfuegbarkeit,
        int position) {
}
