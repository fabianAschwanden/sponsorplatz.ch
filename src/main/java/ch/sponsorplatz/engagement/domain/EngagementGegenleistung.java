package ch.sponsorplatz.engagement.domain;

public record EngagementGegenleistung(
        String typCode,
        boolean aktiv,
        int reichweitePersonen,
        String reichweiteText,
        String verfuegbarkeit,
        int position) {

    public EngagementGegenleistung {
        if (typCode == null || typCode.isBlank()) {
            throw new IllegalArgumentException("Ein Gegenleistungstyp ist erforderlich.");
        }
        if (reichweitePersonen < 1) {
            throw new IllegalArgumentException("Die Reichweite muss mindestens eine Person umfassen.");
        }
        if (position < 0) {
            throw new IllegalArgumentException("Die Position der Gegenleistung ist ungültig.");
        }
        if (verfuegbarkeit == null || verfuegbarkeit.isBlank()) {
            throw new IllegalArgumentException("Die Verfügbarkeit muss angegeben werden.");
        }
    }
}
