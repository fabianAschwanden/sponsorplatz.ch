package ch.sponsorplatz.gegenleistung.domain;

public record Gegenleistung(
        GegenleistungTyp typ,
        int reichweitePersonen,
        String reichweiteText,
        String verfuegbarkeit,
        int position) {

    public Gegenleistung {
        if (typ == null) {
            throw new IllegalArgumentException("Ein Gegenleistungstyp ist erforderlich.");
        }
        if (reichweitePersonen < 1) {
            throw new IllegalArgumentException("Die Reichweite muss mindestens eine Person umfassen.");
        }
        if (reichweiteText != null && reichweiteText.length() > 200) {
            throw new IllegalArgumentException("Der Reichweitentext ist zu lang.");
        }
        if (verfuegbarkeit == null || verfuegbarkeit.isBlank() || verfuegbarkeit.length() > 200) {
            throw new IllegalArgumentException("Die Verfügbarkeit muss angegeben werden.");
        }
        if (position < 0) {
            throw new IllegalArgumentException("Die Position der Gegenleistung ist ungültig.");
        }
    }

    public boolean aktiv() {
        return typ.aktiv();
    }
}
