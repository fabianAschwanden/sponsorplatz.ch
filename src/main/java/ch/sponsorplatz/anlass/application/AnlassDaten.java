package ch.sponsorplatz.anlass.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record AnlassDaten(
        UUID id,
        UUID vereinId,
        String vereinName,
        String name,
        LocalDate datum,
        String ort,
        boolean oeffentlich,
        String kurzlink,
        String angeboteAmStand,
        UUID engagementId,
        boolean wettbewerbAktiv,
        String gewinnnummer,
        Instant gezogenAm,
        long teilnahmen) {
}
