package ch.sponsorplatz.anlass.adapter.out;

import ch.sponsorplatz.anlass.application.AnlassCsrfPort;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;

@Component
public class AnlassCsrfAdapter implements AnlassCsrfPort {

    private final Cache<String, Boolean> tokens = Caffeine.newBuilder()
            .maximumSize(20_000)
            .expireAfterWrite(Duration.ofMinutes(30))
            .build();
    private final SecureRandom zufall = new SecureRandom();

    @Override
    public String erzeugeToken() {
        byte[] bytes = new byte[32];
        zufall.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.put(token, Boolean.TRUE);
        return token;
    }

    @Override
    public boolean verbraucheToken(String token) {
        return token != null && tokens.asMap().remove(token) != null;
    }
}
