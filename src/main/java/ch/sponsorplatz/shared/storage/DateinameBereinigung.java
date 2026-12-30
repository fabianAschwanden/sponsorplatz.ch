package ch.sponsorplatz.shared.storage;

public final class DateinameBereinigung {

    private DateinameBereinigung() {}

    public static String bereinige(String dateiname, int maxLaenge, String ersatzname) {
        String name = dateiname == null ? "" : dateiname;
        int trenner = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        String namesteil = name.substring(trenner + 1);
        StringBuilder bereinigt = new StringBuilder();
        namesteil.codePoints()
                .filter(codePoint -> !Character.isISOControl(codePoint))
                .forEach(bereinigt::appendCodePoint);

        String ergebnis = bereinigt.toString().strip();
        if (ergebnis.isEmpty()) {
            ergebnis = ersatzname;
        }
        int codePointLaenge = ergebnis.codePointCount(0, ergebnis.length());
        if (codePointLaenge > maxLaenge) {
            ergebnis = ergebnis.substring(0, ergebnis.offsetByCodePoints(0, maxLaenge));
        }
        return ergebnis;
    }
}
