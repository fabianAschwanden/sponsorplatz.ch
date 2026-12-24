package ch.sponsorplatz.lead.domain;

import java.time.Instant;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.Objects;

public final class LeadAufbewahrung {

    private LeadAufbewahrung() {
    }

    public static Instant stichtag(Instant jetzt, Period frist) {
        Objects.requireNonNull(jetzt);
        Objects.requireNonNull(frist);
        if (frist.isZero() || frist.isNegative()) {
            throw new IllegalArgumentException("Die Aufbewahrungsfrist muss positiv sein.");
        }
        return jetzt.atZone(ZoneOffset.UTC).minus(frist).toInstant();
    }
}
