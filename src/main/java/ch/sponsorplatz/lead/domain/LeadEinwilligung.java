package ch.sponsorplatz.lead.domain;

import java.time.Instant;
import java.util.Objects;

public record LeadEinwilligung(String zweck, String wortlaut, Instant zeitpunkt) {

    private static final String BERATUNGSANFRAGE_V1 =
            "Version 1: Ich willige ein, dass meine Angaben zur Bearbeitung meiner Beratungsanfrage "
                    + "an die zuständige Agentur und mit Vermerk des Vereins weitergegeben werden.";

    public LeadEinwilligung {
        Objects.requireNonNull(zweck);
        Objects.requireNonNull(wortlaut);
        Objects.requireNonNull(zeitpunkt);
        if (zweck.isBlank() || wortlaut.isBlank()) {
            throw new IllegalArgumentException("Zweck und Wortlaut der Einwilligung sind erforderlich.");
        }
    }

    public static LeadEinwilligung beratungsanfrage(Instant zeitpunkt) {
        return new LeadEinwilligung("BERATUNGSANFRAGE", BERATUNGSANFRAGE_V1, zeitpunkt);
    }
}
