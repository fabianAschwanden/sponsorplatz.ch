package ch.sponsorplatz.anlass.application;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record AnlassVerwaltungView(
        UUID eventId,
        String vereinSlug,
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
        long teilnahmen,
        List<AnlassEngagement> engagements) {

    public AnlassVerwaltungView {
        engagements = List.copyOf(engagements);
    }

    public boolean istGewinnnummerVorhanden() {
        return gewinnnummer != null;
    }
}
