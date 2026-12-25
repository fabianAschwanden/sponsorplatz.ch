package ch.sponsorplatz.home;

import ch.sponsorplatz.shared.config.OeffentlichProperties;

public record BetreiberView(String name, String anschrift, String uid, String kontakt) {

    public BetreiberView {
        name = bereinige(name);
        anschrift = bereinige(anschrift);
        uid = bereinige(uid);
        kontakt = bereinige(kontakt);
    }

    public static BetreiberView aus(OeffentlichProperties.Betreiber betreiber) {
        return new BetreiberView(
                betreiber.getName(), betreiber.getAnschrift(), betreiber.getUid(), betreiber.getKontakt());
    }

    public boolean istVorhanden() {
        return !name.isBlank() || !anschrift.isBlank() || !uid.isBlank() || !kontakt.isBlank();
    }

    private static String bereinige(String wert) {
        return wert == null ? "" : wert;
    }
}
