package ch.sponsorplatz.lead.application;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeadCockpitAblage {

    List<LeadCockpitZeile> findeKontaktzahlen(UUID sponsorId);

    Optional<LeadCockpitZeile> summiereKontaktzahlen(UUID sponsorId);

    List<LeadAgenturCockpitZeile> findeKontaktzahlenFuerAgenturen(List<UUID> agenturIds);
}
