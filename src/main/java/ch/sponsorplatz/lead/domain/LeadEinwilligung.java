package ch.sponsorplatz.lead.domain;

import java.time.Instant;
import java.util.Objects;

public record LeadEinwilligung(String zweck, String wortlaut, Instant zeitpunkt) {

    public LeadEinwilligung {
        Objects.requireNonNull(zweck);
        Objects.requireNonNull(wortlaut);
        Objects.requireNonNull(zeitpunkt);
        if (zweck.isBlank() || wortlaut.isBlank()) {
            throw new IllegalArgumentException("Zweck und Wortlaut der Einwilligung sind erforderlich.");
        }
    }

    public static LeadEinwilligung beratungsanfrage(Instant zeitpunkt, String wortlaut) {
        return new LeadEinwilligung("BERATUNGSANFRAGE", wortlaut, zeitpunkt);
    }
}
