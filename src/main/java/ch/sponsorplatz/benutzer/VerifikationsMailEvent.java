package ch.sponsorplatz.benutzer;

import ch.sponsorplatz.shared.mail.MailNachricht;

import java.util.UUID;

public record VerifikationsMailEvent(UUID benutzerId, String empfaengerEmail, MailNachricht nachricht) {
}
