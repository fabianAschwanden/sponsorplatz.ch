package ch.sponsorplatz.lead.adapter.out;

import ch.sponsorplatz.lead.application.LeadFunktionPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class LeadFunktionAdapter implements LeadFunktionPort {

    private final boolean aktiv;

    public LeadFunktionAdapter(@Value("${sponsorplatz.funktion.kontakte:false}") boolean aktiv) {
        this.aktiv = aktiv;
    }

    @Override
    public boolean istAktiv() {
        return aktiv;
    }
}
