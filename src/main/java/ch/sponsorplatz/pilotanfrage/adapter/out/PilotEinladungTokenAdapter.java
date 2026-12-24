package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.pilotanfrage.application.PilotEinladungToken;
import ch.sponsorplatz.pilotanfrage.application.PilotEinladungTokenPort;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

@Component
public class PilotEinladungTokenAdapter implements PilotEinladungTokenPort {

    private static final SecureRandom ZUFALL = new SecureRandom();

    @Override
    public PilotEinladungToken erzeuge() {
        byte[] zufallsBytes = new byte[32];
        ZUFALL.nextBytes(zufallsBytes);
        String klartext = Base64.getUrlEncoder().withoutPadding().encodeToString(zufallsBytes);
        return new PilotEinladungToken(klartext, hashe(klartext));
    }

    @Override
    public String hashe(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 ist nicht verfügbar.", ex);
        }
    }
}
