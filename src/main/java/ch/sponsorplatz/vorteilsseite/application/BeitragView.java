package ch.sponsorplatz.vorteilsseite.application;

import java.time.LocalDate;

public record BeitragView(
        String absenderName,
        boolean verein,
        String titel,
        String text,
        LocalDate datum,
        String fotoUrl,
        String fotoAlternativtext) {
}
