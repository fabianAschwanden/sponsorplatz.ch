package ch.sponsorplatz.lead.domain;

import java.time.Instant;
import java.util.Objects;

public record LeadStatusAenderung(LeadStatus status, Instant geaendertAm) {

    public LeadStatusAenderung {
        Objects.requireNonNull(status);
        Objects.requireNonNull(geaendertAm);
    }

    public LeadStatusAenderung setze(LeadStatus neuerStatus, Instant zeitpunkt) {
        Objects.requireNonNull(neuerStatus);
        Objects.requireNonNull(zeitpunkt);
        if (status == neuerStatus) {
            return this;
        }
        return new LeadStatusAenderung(neuerStatus, zeitpunkt);
    }
}
