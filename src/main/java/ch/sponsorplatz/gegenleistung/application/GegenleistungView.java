package ch.sponsorplatz.gegenleistung.application;

public record GegenleistungView(
        String typCode,
        String namensSchluessel,
        boolean aktiv,
        int reichweitePersonen,
        String reichweiteText,
        String verfuegbarkeit,
        int position) {
}
