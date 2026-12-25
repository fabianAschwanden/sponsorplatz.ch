package ch.sponsorplatz.engagement.application;

import java.util.List;
import java.util.UUID;

public interface CockpitLeadPort {

    List<CockpitKontaktzahlen> findeKontaktzahlen(UUID sponsorId);

    CockpitKontaktzahlen summiereKontaktzahlen(UUID sponsorId);

    List<CockpitAgenturKontaktzahlen> findeKontaktzahlenFuerAgenturen(List<UUID> agenturIds);
}
