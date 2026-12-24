package ch.sponsorplatz.vorteilsseite.domain;

import java.security.SecureRandom;

public record Kurzlink(String wert) {

    private static final String ZEICHEN = "abcdefghjkmnpqrstuvwxyz23456789";
    private static final SecureRandom ZUFALL = new SecureRandom();

    public Kurzlink {
        if (wert == null || !wert.matches("[a-hjkmnp-z2-9]{8}")) {
            throw new IllegalArgumentException("Der Kurzlink hat ein ungültiges Format.");
        }
    }

    public static Kurzlink neu() {
        StringBuilder wert = new StringBuilder(8);
        for (int stelle = 0; stelle < 8; stelle++) {
            wert.append(ZEICHEN.charAt(ZUFALL.nextInt(ZEICHEN.length())));
        }
        return new Kurzlink(wert.toString());
    }
}
