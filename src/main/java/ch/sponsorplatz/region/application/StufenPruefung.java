package ch.sponsorplatz.region.application;

import ch.sponsorplatz.region.domain.Stufe;

import java.util.List;
import java.util.Optional;

public interface StufenPruefung {
    boolean istFreigeschaltet(Stufe stufe, String plz);

    Optional<String> findeRegionNameZuPlz(String plz);

    List<RegionView> findeFreigeschalteteRegionen(Stufe stufe);
}
