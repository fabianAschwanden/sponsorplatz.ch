package ch.sponsorplatz.anlass.domain;

import java.util.regex.Pattern;

public record Losnummer(String wert) {

    private static final Pattern FORMAT = Pattern.compile("[0-9]{12}");

    public Losnummer {
        if (wert == null || !FORMAT.matcher(wert).matches()) {
            throw new IllegalArgumentException("Die Losnummer ist ungültig.");
        }
    }
}
