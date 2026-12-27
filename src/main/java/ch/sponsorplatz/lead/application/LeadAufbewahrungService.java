package ch.sponsorplatz.lead.application;

import ch.sponsorplatz.lead.domain.LeadAufbewahrung;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LeadAufbewahrungService {

    private static final int STAPELGROESSE = 500;

    private final LeadAblage ablage;
    private final LeadProtokollPort protokoll;
    private final LeadZeitPort zeit;
    private final LeadAufbewahrungsfrist frist;

    public LeadAufbewahrungService(
            LeadAblage ablage,
            LeadProtokollPort protokoll,
            LeadZeitPort zeit,
            LeadAufbewahrungsfrist frist) {
        this.ablage = ablage;
        this.protokoll = protokoll;
        this.zeit = zeit;
        this.frist = frist;
    }

    @Transactional
    public int bereinigeAbgelaufeneKontakte() {
        var stichtag = LeadAufbewahrung.stichtag(zeit.jetzt(), frist.periode());
        int anzahl = 0;
        int geloescht;
        do {
            geloescht = ablage.loescheAbgelaufeneKontakteVor(stichtag, STAPELGROESSE);
            anzahl += geloescht;
        } while (geloescht == STAPELGROESSE);
        protokoll.abgelaufeneKontakteGeloescht(anzahl);
        return anzahl;
    }
}
