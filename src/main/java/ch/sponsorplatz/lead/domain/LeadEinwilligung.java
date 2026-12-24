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
        return beratungsanfrage(zeitpunkt, BERATUNGSANFRAGE_V1);
    }

    public static LeadEinwilligung beratungsanfrage(Instant zeitpunkt, String wortlaut) {
        return new LeadEinwilligung("BERATUNGSANFRAGE", wortlaut, zeitpunkt);
    }

    public static String beratungsanfrageWortlaut() {
        return BERATUNGSANFRAGE_V1;
    }

}
