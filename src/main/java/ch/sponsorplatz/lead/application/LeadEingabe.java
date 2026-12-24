package ch.sponsorplatz.lead.application;

import ch.sponsorplatz.lead.domain.LeadQuelle;

import java.util.UUID;

public record LeadEingabe(
        UUID besitzendeOrganisationId,
        LeadQuelle quelle,
        String bezugArt,
        UUID bezugId,
        String vorname,
        String nachname,
        String telefon,
        String email) {

    @Override
    public String toString() {
        return "LeadEingabe[besitzendeOrganisationId=" + besitzendeOrganisationId
                + ", quelle=" + quelle + ", bezugArt=" + bezugArt + ", bezugId=" + bezugId + "]";
    }
}
