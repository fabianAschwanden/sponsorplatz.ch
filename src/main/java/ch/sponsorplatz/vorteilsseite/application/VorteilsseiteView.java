package ch.sponsorplatz.vorteilsseite.application;

import java.util.List;

public record VorteilsseiteView(
        String vereinName,
        String partnerinAnzeige,
        String kurzlink,
        long anzahlFuerAlle,
        List<String> einloesenSchritte,
        List<VorteilView> vorteile,
        boolean vorschau,
        boolean beispiel) {

    public VorteilsseiteView(
            String vereinName, String partnerinAnzeige, String kurzlink, long anzahlFuerAlle,
            List<String> einloesenSchritte, List<VorteilView> vorteile, boolean vorschau) {
        this(vereinName, partnerinAnzeige, kurzlink, anzahlFuerAlle, einloesenSchritte, vorteile, vorschau, false);
    }

    public VorteilsseiteView {
        einloesenSchritte = List.copyOf(einloesenSchritte);
        vorteile = List.copyOf(vorteile);
    }
}
