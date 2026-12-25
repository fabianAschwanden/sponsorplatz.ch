package ch.sponsorplatz.anlass.application;

import java.util.UUID;

public interface AnlassKontaktPort {

    AnlassKontaktErgebnis legeKontaktAn(
            UUID sponsorId,
            UUID eventId,
            String vorname,
            String nachname,
            String telefon,
            String email,
            String einwilligungsWortlaut);
}
