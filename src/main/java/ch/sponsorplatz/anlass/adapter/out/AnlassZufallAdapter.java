package ch.sponsorplatz.anlass.adapter.out;

import ch.sponsorplatz.anlass.application.AnlassZufallPort;
import ch.sponsorplatz.anlass.domain.Kurzlink;
import ch.sponsorplatz.anlass.domain.Losnummer;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;

@Component
public class AnlassZufallAdapter implements AnlassZufallPort {

    private static final long LOSNUMMER_BEREICH = 1_000_000_000_000L;

    private final SecureRandom zufall = new SecureRandom();

    @Override
    public Kurzlink erzeugeKurzlink() {
        byte[] bytes = new byte[18];
        zufall.nextBytes(bytes);
        return new Kurzlink(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
    }

    @Override
    public Losnummer erzeugeLosnummer() {
        return new Losnummer("%012d".formatted(zufall.nextLong(LOSNUMMER_BEREICH)));
    }

    @Override
    public int index(int anzahl) {
        return zufall.nextInt(anzahl);
    }
}
