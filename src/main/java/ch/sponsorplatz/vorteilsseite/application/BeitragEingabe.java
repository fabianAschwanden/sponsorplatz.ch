package ch.sponsorplatz.vorteilsseite.application;

import java.time.LocalDate;
import java.util.UUID;

public record BeitragEingabe(
        String titel,
        String text,
        LocalDate datum,
        UUID fotoId,
        String fotoAlternativtext) {
}
