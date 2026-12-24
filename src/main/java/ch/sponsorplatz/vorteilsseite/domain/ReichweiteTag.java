package ch.sponsorplatz.vorteilsseite.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;

public record ReichweiteTag(LocalDate wert) {

    public static final ZoneId ZEITZONE = ZoneId.of("Europe/Zurich");

    public ReichweiteTag {
        Objects.requireNonNull(wert);
    }

    public static ReichweiteTag aus(Instant zeitpunkt) {
        return new ReichweiteTag(zeitpunkt.atZone(ZEITZONE).toLocalDate());
    }
}
