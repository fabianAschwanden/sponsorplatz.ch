package ch.sponsorplatz.gegenleistung.application;

public record GegenleistungView(
        String typCode,
        String namensSchluessel,
        boolean aktiv,
        Integer reichweitePersonen,
        String reichweiteText,
        String verfuegbarkeit,
        int position) {
}
