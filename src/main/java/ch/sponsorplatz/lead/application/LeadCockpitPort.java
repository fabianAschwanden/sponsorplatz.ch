package ch.sponsorplatz.lead.application;

import java.util.List;
import java.util.UUID;

public interface LeadCockpitPort {

    List<LeadCockpitZeile> findeKontaktzahlen(UUID sponsorId);

    LeadCockpitZeile summiereKontaktzahlen(UUID sponsorId);

    List<LeadAgenturCockpitZeile> findeKontaktzahlenFuerAgenturen(List<UUID> agenturIds);
}
