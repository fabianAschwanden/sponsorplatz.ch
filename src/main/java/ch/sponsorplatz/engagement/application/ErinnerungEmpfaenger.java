package ch.sponsorplatz.engagement.application;

import java.util.UUID;

public record ErinnerungEmpfaenger(UUID userId, String email, String sprache) {
}
