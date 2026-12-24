package ch.sponsorplatz.gegenleistung.application;

import ch.sponsorplatz.gegenleistung.domain.GegenleistungCode;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public interface GegenleistungPaketAnwendung {

    List<GegenleistungTypView> katalog();

    List<GegenleistungView> findeNachPaket(UUID paketId);

    Map<UUID, List<GegenleistungView>> findeAktiveNachPaketen(List<UUID> paketIds);

    Set<UUID> findeAktivierbarePaketIds(List<UUID> paketIds);

    void speichere(UUID paketId, List<GegenleistungEingabe> eingaben);

    static boolean istBekannterTypCode(String code) {
        return GegenleistungCode.istBekannt(code);
    }

    default GegenleistungPaketUebersicht uebersicht(UUID paketId) {
        List<GegenleistungView> gegenleistungen = findeNachPaket(paketId);
        return GegenleistungPaketUebersicht.aus(gegenleistungen);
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
        return GegenleistungPaketUebersicht.aus(gegenleistungen);
    }
}
