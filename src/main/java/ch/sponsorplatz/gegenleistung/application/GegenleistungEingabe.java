package ch.sponsorplatz.gegenleistung.application;

public record GegenleistungEingabe(
        String typCode,
        Integer reichweitePersonen,
        String reichweiteText,
        String verfuegbarkeit) {
}
