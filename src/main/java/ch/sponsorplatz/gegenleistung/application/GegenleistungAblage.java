package ch.sponsorplatz.gegenleistung.application;

import ch.sponsorplatz.gegenleistung.domain.Gegenleistung;
import ch.sponsorplatz.gegenleistung.domain.GegenleistungPaket;
import ch.sponsorplatz.gegenleistung.domain.GegenleistungTyp;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public interface GegenleistungAblage {

    List<GegenleistungTyp> katalog();

    List<Gegenleistung> findeNachPaket(UUID paketId);

    Map<UUID, List<Gegenleistung>> findeAktiveNachPaketen(List<UUID> paketIds);

    Set<UUID> findeAktivierbarePaketIds(List<UUID> paketIds);

    void ersetzeFuerPaket(GegenleistungPaket paket);

    Map<String, GegenleistungTyp> findeTypen();
}
