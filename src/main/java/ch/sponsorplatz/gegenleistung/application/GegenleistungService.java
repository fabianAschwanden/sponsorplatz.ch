package ch.sponsorplatz.gegenleistung.application;

import ch.sponsorplatz.gegenleistung.domain.Gegenleistung;
import ch.sponsorplatz.gegenleistung.domain.GegenleistungCode;
import ch.sponsorplatz.gegenleistung.domain.GegenleistungPaket;
import ch.sponsorplatz.gegenleistung.domain.GegenleistungTyp;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

public class GegenleistungService implements GegenleistungPaketAnwendung {

    private final GegenleistungAblage ablage;

    public GegenleistungService(GegenleistungAblage ablage) {
        this.ablage = ablage;
    }

    @Override
    public List<GegenleistungTypView> katalog() {
        return ablage.katalog().stream()
                .map(typ -> new GegenleistungTypView(
                        typ.code(), GegenleistungCode.namensSchluessel(typ.code()), typ.aktiv(), typ.position()))
                .toList();
    }

    @Override
    public List<GegenleistungView> findeNachPaket(UUID paketId) {
        return ablage.findeNachPaket(paketId).stream().map(this::alsView).toList();
    }

    @Override
    public Map<UUID, List<GegenleistungView>> findeAktiveNachPaketen(List<UUID> paketIds) {
        return ablage.findeAktiveNachPaketen(paketIds).entrySet().stream()
                .collect(java.util.stream.Collectors.toUnmodifiableMap(
                        Map.Entry::getKey,
                        eintrag -> eintrag.getValue().stream().map(this::alsView).toList()));
    }

    @Override
    public Set<UUID> findeAktivierbarePaketIds(List<UUID> paketIds) {
        return Set.copyOf(ablage.findeAktivierbarePaketIds(paketIds));
    }

    @Override
    public void speichere(UUID paketId, List<GegenleistungEingabe> eingaben) {
        var typen = ablage.findeTypen();
        List<GegenleistungEingabe> sichereEingaben = eingaben == null ? List.of() : eingaben;
        List<Gegenleistung> gegenleistungen = IntStream.range(0, sichereEingaben.size())
                .mapToObj(position -> erstelle(sichereEingaben.get(position), position, typen))
                .toList();
        ablage.ersetzeFuerPaket(new GegenleistungPaket(paketId, gegenleistungen));
    }

    private Gegenleistung erstelle(
            GegenleistungEingabe eingabe, int position, Map<String, GegenleistungTyp> typen) {
        if (eingabe == null) {
            throw new IllegalArgumentException("Eine Gegenleistung ist unvollständig.");
        }
        if (!GegenleistungCode.istBekannt(eingabe.typCode())) {
            throw new IllegalArgumentException("Unbekannter Gegenleistungstyp.");
        }
        GegenleistungTyp typ = typen.get(eingabe.typCode());
        if (typ == null) {
            throw new IllegalArgumentException("Der Gegenleistungstyp ist nicht verfügbar.");
        }
        if (eingabe.reichweitePersonen() == null) {
            throw new IllegalArgumentException("Die Reichweite muss angegeben werden.");
        }
        return new Gegenleistung(typ, eingabe.reichweitePersonen(), eingabe.reichweiteText(),
                eingabe.verfuegbarkeit(), position);
    }

    private GegenleistungView alsView(Gegenleistung gegenleistung) {
        return new GegenleistungView(
                gegenleistung.typ().code(),
                GegenleistungCode.namensSchluessel(gegenleistung.typ().code()),
                gegenleistung.aktiv(),
                gegenleistung.reichweitePersonen(),
                gegenleistung.reichweiteText(),
                gegenleistung.verfuegbarkeit(),
                gegenleistung.position());
    }
}
