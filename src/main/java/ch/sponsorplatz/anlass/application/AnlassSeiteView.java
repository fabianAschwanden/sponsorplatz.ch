package ch.sponsorplatz.anlass.application;

import java.time.LocalDate;
import java.util.UUID;

public record AnlassSeiteView(
        String kurzlink,
        UUID eventId,
        String name,
        LocalDate datum,
        String ort,
        String angeboteAmStand,
        String sponsorName,
        boolean wettbewerbAktiv,
        String gewinnnummer,
        boolean kontaktMoeglich,
        String einwilligungsWortlaut,
        String einwilligungsKennung,
        String teilnahmeCsrfToken,
        String kontaktCsrfToken) {
}
