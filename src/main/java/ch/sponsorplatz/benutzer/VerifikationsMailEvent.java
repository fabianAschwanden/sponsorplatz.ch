package ch.sponsorplatz.benutzer;

import java.util.UUID;

public record VerifikationsMailEvent(UUID benutzerId, String empfaengerEmail, String betreff, String htmlInhalt) {
}
