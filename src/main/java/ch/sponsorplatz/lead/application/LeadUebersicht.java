package ch.sponsorplatz.lead.application;

import ch.sponsorplatz.lead.domain.LeadQuelle;

import java.time.Instant;
import java.util.UUID;

public record LeadUebersicht(
        UUID id,
        LeadQuelle quelle,
        String bezugArt,
        UUID bezugId,
        String vorname,
        String nachname,
        String telefon,
        String email,
        Instant erstelltAm) {

    @Override
    public String toString() {
        return "LeadUebersicht[id=" + id + ", quelle=" + quelle + "]";
    }
}
