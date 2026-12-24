package ch.sponsorplatz.lead.adapter.out;

import ch.sponsorplatz.lead.application.LeadZeitPort;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

@Component
public class LeadZeitAdapter implements LeadZeitPort {

    private final Clock clock;

    public LeadZeitAdapter(@Qualifier("leadClock") Clock clock) {
        this.clock = clock;
    }

    @Override
    public Instant jetzt() {
        return clock.instant();
    }
}
