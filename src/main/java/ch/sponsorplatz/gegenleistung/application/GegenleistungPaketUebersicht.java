package ch.sponsorplatz.gegenleistung.application;

import java.util.List;

public record GegenleistungPaketUebersicht(
        List<GegenleistungView> gegenleistungen,
        int aktiveAnzahl,
        int passiveAnzahl,
        boolean aktivierbar) {

    public GegenleistungPaketUebersicht {
        gegenleistungen = List.copyOf(gegenleistungen);
    }
}
