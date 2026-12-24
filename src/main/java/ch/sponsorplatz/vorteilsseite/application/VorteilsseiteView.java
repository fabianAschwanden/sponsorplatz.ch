package ch.sponsorplatz.vorteilsseite.application;

import java.util.List;

public record VorteilsseiteView(
        String vereinName,
        String partnerinAnzeige,
        String kurzlink,
        long anzahlFuerAlle,
        List<VorteilView> vorteile,
        boolean vorschau) {

    public VorteilsseiteView {
        vorteile = List.copyOf(vorteile);
    }
}
