package ch.sponsorplatz.engagement.adapter.out;

import ch.sponsorplatz.engagement.application.CockpitKontaktzahlen;
import ch.sponsorplatz.engagement.application.CockpitLeadPort;
import ch.sponsorplatz.engagement.application.CockpitAgenturKontaktzahlen;
import ch.sponsorplatz.lead.application.LeadAgenturCockpitZeile;
import ch.sponsorplatz.lead.application.LeadCockpitPort;
import ch.sponsorplatz.lead.application.LeadCockpitZeile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class LeadCockpitAdapter implements CockpitLeadPort {

    private final LeadCockpitPort leadCockpit;

    public LeadCockpitAdapter(LeadCockpitPort leadCockpit) {
        this.leadCockpit = leadCockpit;
    }

    @Override
    public List<CockpitKontaktzahlen> findeKontaktzahlen(UUID sponsorId) {
        return leadCockpit.findeKontaktzahlen(sponsorId).stream()
                .map(LeadCockpitAdapter::zuKontaktzahlen)
                .toList();
    }

    @Override
    public CockpitKontaktzahlen summiereKontaktzahlen(UUID sponsorId) {
        return zuKontaktzahlen(leadCockpit.summiereKontaktzahlen(sponsorId));
    }

    @Override
    public List<CockpitAgenturKontaktzahlen> findeKontaktzahlenFuerAgenturen(List<UUID> agenturIds) {
        return leadCockpit.findeKontaktzahlenFuerAgenturen(agenturIds).stream()
                .map(LeadCockpitAdapter::zuKontaktzahlen)
                .toList();
    }

    private static CockpitKontaktzahlen zuKontaktzahlen(LeadCockpitZeile zeile) {
        return new CockpitKontaktzahlen(
                zeile.engagementId(), zeile.kontakte(), zeile.beratungen(), zeile.kunden());
    }

    private static CockpitAgenturKontaktzahlen zuKontaktzahlen(LeadAgenturCockpitZeile zeile) {
        return new CockpitAgenturKontaktzahlen(
                zeile.agenturId(), zeile.kontakte(), zeile.beratungen(), zeile.kunden());
    }
}
