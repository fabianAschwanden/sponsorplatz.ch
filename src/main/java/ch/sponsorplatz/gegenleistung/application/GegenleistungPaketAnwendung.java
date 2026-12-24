package ch.sponsorplatz.gegenleistung.application;

import java.util.List;
import java.util.UUID;

public interface GegenleistungPaketAnwendung {

    List<GegenleistungTypView> katalog();

    List<GegenleistungView> findeNachPaket(UUID paketId);

    void speichere(UUID paketId, List<GegenleistungEingabe> eingaben);
}
