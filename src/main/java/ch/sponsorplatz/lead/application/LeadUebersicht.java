package ch.sponsorplatz.lead.application;

import ch.sponsorplatz.lead.domain.LeadQuelle;
import ch.sponsorplatz.lead.domain.LeadStatus;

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
        Instant erstelltAm,
        LeadStatus status,
        Instant statusGeaendertAm) {

    @Override
    public String toString() {
        return "LeadUebersicht[id=" + id + ", quelle=" + quelle + "]";
    }
}
