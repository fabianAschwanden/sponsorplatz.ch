package ch.sponsorplatz.vorteilsseite.application;

import java.time.LocalDate;
import java.util.UUID;

public record BeitragPflegeView(
        UUID id,
        String absenderName,
        boolean eigenerBeitrag,
        String titel,
        String text,
        LocalDate datum,
        UUID fotoId,
        String fotoUrl,
        String fotoAlternativtext) {
}
