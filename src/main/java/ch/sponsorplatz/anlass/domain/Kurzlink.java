package ch.sponsorplatz.anlass.domain;

import java.util.regex.Pattern;

public record Kurzlink(String wert) {

    private static final Pattern FORMAT = Pattern.compile("[A-Za-z0-9_-]{24}");

    public Kurzlink {
        if (wert == null || !FORMAT.matcher(wert).matches()) {
            throw new IllegalArgumentException("Der Kurzlink ist ungültig.");
        }
    }
}
