package ch.sponsorplatz.gegenleistung.application;

import ch.sponsorplatz.gegenleistung.domain.GegenleistungPaket;

import java.util.List;

public record GegenleistungPaketUebersicht(
        List<GegenleistungView> gegenleistungen,
        int aktiveAnzahl,
        int passiveAnzahl,
        boolean aktivierbar) {

    public GegenleistungPaketUebersicht {
        gegenleistungen = List.copyOf(gegenleistungen);
    }

    public static GegenleistungPaketUebersicht aus(List<GegenleistungView> gegenleistungen) {
        List<GegenleistungView> kopie = List.copyOf(gegenleistungen);
        var aktivierbarkeit = GegenleistungPaket.berechneAktivierbarkeit(
                kopie.stream().map(GegenleistungView::aktiv).toList());
        return new GegenleistungPaketUebersicht(
                kopie, aktivierbarkeit.aktiveAnzahl(), aktivierbarkeit.passiveAnzahl(),
                aktivierbarkeit.aktivierbar());
    }
}
