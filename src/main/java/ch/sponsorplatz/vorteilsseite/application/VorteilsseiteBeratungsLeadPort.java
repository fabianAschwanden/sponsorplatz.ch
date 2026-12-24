package ch.sponsorplatz.vorteilsseite.application;

import java.util.UUID;

public interface VorteilsseiteBeratungsLeadPort {

    VorteilsseiteBeratungsLeadErgebnis legeKontaktAn(
            UUID partnerId,
            UUID vorteilsseiteId,
            String vorname,
            String nachname,
            String telefon,
            String email,
            String einwilligungsWortlaut);
}
