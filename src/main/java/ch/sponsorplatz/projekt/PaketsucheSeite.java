package ch.sponsorplatz.projekt;

import ch.sponsorplatz.organisation.VereinsSportart;
import ch.sponsorplatz.region.application.RegionView;

import java.util.List;

public record PaketsucheSeite(
        List<PaketsucheTreffer> treffer,
        List<RegionView> regionen,
        List<PaketsucheFilterChip> erkannteFilter,
        String suchbegriff,
        String regionCode,
        VereinsSportart sportart,
        boolean nurAktivierbare,
        int seite,
        int seiten,
        long anzahlTreffer) {

    public PaketsucheSeite {
        treffer = List.copyOf(treffer);
        regionen = List.copyOf(regionen);
        erkannteFilter = List.copyOf(erkannteFilter);
    }

    public boolean hatVorherigeSeite() {
        return seite > 0;
    }

    public boolean hatNaechsteSeite() {
        return seite + 1 < seiten;
    }
}
