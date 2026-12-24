package ch.sponsorplatz.gegenleistung.application;

import ch.sponsorplatz.gegenleistung.domain.GegenleistungPaket;
import ch.sponsorplatz.gegenleistung.domain.GegenleistungPaketAktivierbarkeit;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public interface GegenleistungPaketAnwendung {

    List<GegenleistungTypView> katalog();

    List<GegenleistungView> findeNachPaket(UUID paketId);

    Map<UUID, List<GegenleistungView>> findeAktiveNachPaketen(List<UUID> paketIds);

    void speichere(UUID paketId, List<GegenleistungEingabe> eingaben);

    default GegenleistungPaketUebersicht uebersicht(UUID paketId) {
        List<GegenleistungView> gegenleistungen = findeNachPaket(paketId);
        GegenleistungPaketAktivierbarkeit aktivierbarkeit = GegenleistungPaket.berechneAktivierbarkeit(
                gegenleistungen.stream().map(GegenleistungView::aktiv).toList());
        return new GegenleistungPaketUebersicht(
                gegenleistungen, aktivierbarkeit.aktiveAnzahl(), aktivierbarkeit.passiveAnzahl(),
                aktivierbarkeit.aktivierbar());
    }

    default GegenleistungPaketUebersicht vorschau(List<GegenleistungEingabe> eingaben) {
        Map<String, GegenleistungTypView> katalogNachCode = katalog().stream()
                .collect(Collectors.toMap(GegenleistungTypView::code, Function.identity()));
        List<GegenleistungView> gegenleistungen = (eingaben == null ? List.<GegenleistungEingabe>of() : eingaben)
                .stream()
                .filter(eingabe -> eingabe != null && katalogNachCode.containsKey(eingabe.typCode()))
                .map(eingabe -> {
                    GegenleistungTypView typ = katalogNachCode.get(eingabe.typCode());
                    return new GegenleistungView(
                            typ.code(), typ.namensSchluessel(), typ.aktiv(),
                            eingabe.reichweitePersonen(),
                            eingabe.reichweiteText(), eingabe.verfuegbarkeit(), 0);
                })
                .toList();
        GegenleistungPaketAktivierbarkeit aktivierbarkeit = GegenleistungPaket.berechneAktivierbarkeit(
                gegenleistungen.stream().map(GegenleistungView::aktiv).toList());
        return new GegenleistungPaketUebersicht(
                gegenleistungen, aktivierbarkeit.aktiveAnzahl(), aktivierbarkeit.passiveAnzahl(),
                aktivierbarkeit.aktivierbar());
    }
}
