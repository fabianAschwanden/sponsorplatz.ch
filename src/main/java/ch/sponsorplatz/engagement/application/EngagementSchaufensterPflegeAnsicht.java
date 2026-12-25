package ch.sponsorplatz.engagement.application;

public record EngagementSchaufensterPflegeAnsicht(
        boolean freigegeben,
        String bringtVerein,
        String bringtSponsor,
        String bringtMitglieder) {
}
