package ch.sponsorplatz.gegenleistung.domain;

public record GegenleistungTyp(String code, boolean aktiv, int position) {

    public GegenleistungTyp {
        if (!GegenleistungCode.istBekannt(code)) {
            throw new IllegalArgumentException("Unbekannter Gegenleistungstyp.");
        }
        if (position < 0) {
            throw new IllegalArgumentException("Die Position des Gegenleistungstyps ist ungültig.");
        }
    }
}
