package ch.sponsorplatz.engagement.adapter.out;

import ch.sponsorplatz.engagement.application.CockpitKontaktzahlen;
import ch.sponsorplatz.engagement.application.CockpitLeadPort;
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

    private static CockpitKontaktzahlen zuKontaktzahlen(LeadCockpitZeile zeile) {
        return new CockpitKontaktzahlen(
                zeile.engagementId(), zeile.kontakte(), zeile.beratungen(), zeile.kunden());
    }
}
