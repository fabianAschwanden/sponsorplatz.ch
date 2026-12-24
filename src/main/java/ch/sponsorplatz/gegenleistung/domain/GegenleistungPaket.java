package ch.sponsorplatz.gegenleistung.domain;

import java.util.List;
import java.util.UUID;

public record GegenleistungPaket(UUID paketId, List<Gegenleistung> gegenleistungen) {

    public GegenleistungPaket {
        if (paketId == null) {
            throw new IllegalArgumentException("Ein Paket ist erforderlich.");
        }
        if (gegenleistungen == null || gegenleistungen.isEmpty()) {
            throw new IllegalArgumentException("Mindestens eine Gegenleistung ist erforderlich.");
        }
        gegenleistungen = List.copyOf(gegenleistungen);
    }

    public static GegenleistungPaketAktivierbarkeit berechneAktivierbarkeit(List<Boolean> aktivitaeten) {
        int aktive = (int) aktivitaeten.stream().filter(Boolean.TRUE::equals).count();
        int passive = aktivitaeten.size() - aktive;
        return new GegenleistungPaketAktivierbarkeit(aktive, passive, aktive > 0);
    }
}
