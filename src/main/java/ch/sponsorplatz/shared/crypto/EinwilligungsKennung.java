package ch.sponsorplatz.shared.crypto;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;

public final class EinwilligungsKennung {

    private EinwilligungsKennung() {
    }

    public static String berechne(String... werte) {
        StringBuilder inhalt = new StringBuilder();
        for (String wert : werte) {
            String erforderlich = Objects.requireNonNull(wert);
            inhalt.append(erforderlich.length()).append(':').append(erforderlich);
        }
        try {
            byte[] kennung = MessageDigest.getInstance("SHA-256")
                    .digest(inhalt.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(kennung);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Die Einwilligungskennung konnte nicht berechnet werden.", ex);
        }
    }
}
