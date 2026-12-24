package ch.sponsorplatz.lead.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.Period;

import static org.assertj.core.api.Assertions.assertThat;

class LeadAufbewahrungTest {

    @Test
    void berechnetDieGrenzeExaktZwölfMonateZurueck() {
        Instant jetzt = Instant.parse("2026-12-25T10:15:30Z");

        assertThat(LeadAufbewahrung.stichtag(jetzt, Period.ofMonths(12)))
                .isEqualTo(Instant.parse("2025-12-25T10:15:30Z"));
    }
}
