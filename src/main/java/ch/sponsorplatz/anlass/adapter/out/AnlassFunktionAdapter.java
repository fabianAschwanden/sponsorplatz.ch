package ch.sponsorplatz.anlass.adapter.out;

import ch.sponsorplatz.anlass.application.AnlassFunktionPort;
import ch.sponsorplatz.lead.application.LeadFunktionPort;
import org.springframework.stereotype.Component;

@Component
public class AnlassFunktionAdapter implements AnlassFunktionPort {

    private final LeadFunktionPort leadFunktion;

    public AnlassFunktionAdapter(LeadFunktionPort leadFunktion) {
        this.leadFunktion = leadFunktion;
    }

    @Override
    public boolean kontakteAktiv() {
        return leadFunktion.istAktiv();
    }
}
