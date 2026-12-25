package ch.sponsorplatz.engagement.application;

import java.math.BigDecimal;

public record AgenturMarkeKennzahlen(
        BigDecimal betragChf, long engagemente, long kontakte, long beratungen, long kunden) {

    public AgenturMarkeKennzahlen addiere(AgenturMarkeKennzahlen andere) {
        return new AgenturMarkeKennzahlen(
                betragChf.add(andere.betragChf),
                engagemente + andere.engagemente,
                kontakte + andere.kontakte,
                beratungen + andere.beratungen,
                kunden + andere.kunden);
    }

    public static AgenturMarkeKennzahlen leer() {
        return new AgenturMarkeKennzahlen(BigDecimal.ZERO, 0, 0, 0, 0);
    }
}
