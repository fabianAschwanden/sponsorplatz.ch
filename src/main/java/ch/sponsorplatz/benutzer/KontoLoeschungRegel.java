package ch.sponsorplatz.benutzer;

import java.util.regex.Pattern;

public final class KontoLoeschungRegel {

    public static final String PLATZHALTER = "Gelöschte Person";

    private KontoLoeschungRegel() {
    }

    public static void pruefeLetzteEigentuemerschaft(boolean istLetzteEigentuemerschaft) {
        if (istLetzteEigentuemerschaft) {
            throw new IllegalStateException(
                    "Übertrage zuerst die Eigentümerschaft oder verlange die Löschung der Organisation.");
        }
    }

    public static String pseudonymisiere(String text, String name, String email) {
        if (text == null) {
            return null;
        }
        return ersetze(ersetze(text, email), name);
    }

    private static String ersetze(String text, String personenangabe) {
        if (personenangabe == null || personenangabe.isBlank()) {
            return text;
        }
        return Pattern.compile(Pattern.quote(personenangabe), Pattern.CASE_INSENSITIVE)
                .matcher(text)
                .replaceAll(PLATZHALTER);
    }
}
