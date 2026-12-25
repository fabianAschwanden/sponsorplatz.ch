package ch.sponsorplatz.lead.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class LeadCockpitService implements LeadCockpitPort {

    private final LeadCockpitAblage ablage;
    private final LeadFunktionPort funktion;

    public LeadCockpitService(LeadCockpitAblage ablage, LeadFunktionPort funktion) {
        this.ablage = ablage;
        this.funktion = funktion;
    }

    @Override
    public List<LeadCockpitZeile> findeKontaktzahlen(UUID sponsorId) {
        pruefeFunktion();
        return ablage.findeKontaktzahlen(sponsorId);
    }

    @Override
    public LeadCockpitZeile summiereKontaktzahlen(UUID sponsorId) {
        pruefeFunktion();
        return ablage.summiereKontaktzahlen(sponsorId)
                .orElse(new LeadCockpitZeile(null, 0, 0, 0));
    }

    @Override
    public List<LeadAgenturCockpitZeile> findeKontaktzahlenFuerAgenturen(List<UUID> agenturIds) {
        pruefeFunktion();
        if (agenturIds.isEmpty()) {
            return List.of();
        }
        return ablage.findeKontaktzahlenFuerAgenturen(agenturIds);
    }

    private void pruefeFunktion() {
        if (!funktion.istAktiv()) {
            throw new LeadFunktionDeaktiviertException();
        }
    }
}
