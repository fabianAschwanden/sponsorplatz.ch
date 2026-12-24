package ch.sponsorplatz.lead.application;

import ch.sponsorplatz.lead.domain.LeadAufbewahrung;
import ch.sponsorplatz.lead.domain.LeadStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Period;

@Service
public class LeadAufbewahrungService {

    private final LeadAblage ablage;
    private final LeadProtokollPort protokoll;
    private final LeadZeitPort zeit;
    private final Period frist;

    public LeadAufbewahrungService(
            LeadAblage ablage,
            LeadProtokollPort protokoll,
            LeadZeitPort zeit,
            Period frist) {
        this.ablage = ablage;
        this.protokoll = protokoll;
        this.zeit = zeit;
        this.frist = frist;
    }

    @Transactional
    public int bereinigeAbgelaufeneKontakte() {
        int anzahl = ablage.loescheNeueKontakteVor(LeadAufbewahrung.stichtag(zeit.jetzt(), frist));
        protokoll.abgelaufeneKontakteGeloescht(anzahl);
        return anzahl;
    }
}
