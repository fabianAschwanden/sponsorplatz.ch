package ch.sponsorplatz.projekt;

import ch.sponsorplatz.gegenleistung.application.GegenleistungView;

import java.util.List;

public record PaketsucheTreffer(
        String paketName,
        String projektName,
        String projektSlug,
        String vereinsName,
        String vereinsSlug,
        String regionName,
        List<GegenleistungView> aktiveGegenleistungen) {

    public PaketsucheTreffer {
        aktiveGegenleistungen = List.copyOf(aktiveGegenleistungen);
    }
}
