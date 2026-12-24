package ch.sponsorplatz.lead.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Lead(
        UUID id,
        UUID besitzendeOrganisationId,
        LeadQuelle quelle,
        String bezugArt,
        UUID bezugId,
        String vorname,
        String nachname,
        String telefon,
        String email,
        Instant erstelltAm,
        String widerrufsTokenHash,
        LeadEinwilligung einwilligung) {

    public Lead {
        Objects.requireNonNull(id);
        Objects.requireNonNull(besitzendeOrganisationId);
        if (quelle == null) {
            throw new IllegalArgumentException("Die Quelle des Kontakts ist erforderlich.");
        }
        Objects.requireNonNull(bezugId);
        Objects.requireNonNull(erstelltAm);
        if (einwilligung == null) {
            throw new IllegalArgumentException("Ein Kontakt braucht eine aktive Einwilligung.");
        }
        bezugArt = erforderlich(bezugArt, "Die Art des Bezugs ist erforderlich.");
        vorname = erforderlich(vorname, "Der Vorname ist erforderlich.");
        nachname = erforderlich(nachname, "Der Nachname ist erforderlich.");
        telefon = optional(telefon);
        email = optional(email);
        if (telefon == null && email == null) {
            throw new IllegalArgumentException("Mindestens ein Kontaktweg ist erforderlich.");
        }
        if (widerrufsTokenHash == null || !widerrufsTokenHash.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Der Widerrufs-Token muss als SHA-256-Hash vorliegen.");
        }
    }

    @Override
    public String toString() {
        return "Lead[id=" + id + ", quelle=" + quelle + "]";
    }

    private static String erforderlich(String wert, String meldung) {
        if (wert == null || wert.isBlank()) {
            throw new IllegalArgumentException(meldung);
        }
        return wert.strip();
    }

    private static String optional(String wert) {
        if (wert == null || wert.isBlank()) {
            return null;
        }
        return wert.strip();
    }
}
