package ch.sponsorplatz.engagement.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class CockpitService {

    private final CockpitAblage ablage;
    private final CockpitLeadPort kontakte;

    public CockpitService(CockpitAblage ablage, CockpitLeadPort kontakte) {
        this.ablage = ablage;
        this.kontakte = kontakte;
    }

    public CockpitAnsicht findeFuerSponsor(UUID sponsorId, boolean kontakteAktiv) {
        List<CockpitEngagement> engagements = ablage.findeEngagements(sponsorId);
        Map<UUID, CockpitKontaktzahlen> kontaktzahlenJeEngagement = new HashMap<>();
        CockpitKontaktzahlen ohneEngagement = null;
        CockpitKontaktzahlen summeKontakte = new CockpitKontaktzahlen(null, 0, 0, 0);

        if (kontakteAktiv) {
            for (CockpitKontaktzahlen zahlen : kontakte.findeKontaktzahlen(sponsorId)) {
                if (zahlen.engagementId() == null) {
                    ohneEngagement = zahlen;
                } else {
                    kontaktzahlenJeEngagement.put(zahlen.engagementId(), zahlen);
                }
            }
            summeKontakte = kontakte.summiereKontaktzahlen(sponsorId);
        }

        List<CockpitZeile> zeilen = new ArrayList<>(engagements.size() + 1);
        for (CockpitEngagement engagement : engagements) {
            CockpitKontaktzahlen zahlen = kontaktzahlenJeEngagement.getOrDefault(
                    engagement.id(), new CockpitKontaktzahlen(engagement.id(), 0, 0, 0));
            zeilen.add(new CockpitZeile(
                    engagement.id(), engagement.vereinName(), engagement.paketName(), engagement.betragChf(),
                    zahlen.kontakte(), zahlen.beratungen(), zahlen.kunden(), false));
        }
        if (kontakteAktiv && ohneEngagement != null) {
            zeilen.add(new CockpitZeile(
                    null, null, null, null, ohneEngagement.kontakte(), ohneEngagement.beratungen(),
                    ohneEngagement.kunden(), true));
        }

        return new CockpitAnsicht(
                zeilen,
                new CockpitSumme(
                        ablage.summiereBetrag(sponsorId).orElse(null),
                        summeKontakte.kontakte(),
                        summeKontakte.beratungen(),
                        summeKontakte.kunden()),
                kontakteAktiv);
    }
}
