package ch.sponsorplatz.anlass.adapter.out;

import ch.sponsorplatz.anlass.application.AnlassZeitPort;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

@Component
public class AnlassZeitAdapter implements AnlassZeitPort {

    private final Clock clock;

    public AnlassZeitAdapter(Clock clock) {
        this.clock = clock;
    }

    @Override
    public Instant jetzt() {
        return clock.instant();
    }
}
