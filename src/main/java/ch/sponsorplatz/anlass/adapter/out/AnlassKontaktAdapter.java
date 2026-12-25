package ch.sponsorplatz.anlass.adapter.out;

import ch.sponsorplatz.anlass.application.AnlassKontaktErgebnis;
import ch.sponsorplatz.anlass.application.AnlassKontaktPort;
import ch.sponsorplatz.lead.application.LeadEingangPort;
import ch.sponsorplatz.lead.application.LeadEingabe;
import ch.sponsorplatz.lead.domain.LeadQuelle;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class AnlassKontaktAdapter implements AnlassKontaktPort {

    private final LeadEingangPort leads;

    public AnlassKontaktAdapter(LeadEingangPort leads) {
        this.leads = leads;
    }

    @Override
    public AnlassKontaktErgebnis legeKontaktAn(
            UUID sponsorId,
            UUID eventId,
            String vorname,
            String nachname,
            String telefon,
            String email,
            String einwilligungsWortlaut) {
        var ergebnis = leads.legeKontaktAn(
                new LeadEingabe(
                        sponsorId,
                        LeadQuelle.ANLASS,
                        "ANLASS",
                        eventId,
                        vorname,
                        nachname,
                        telefon,
                        email),
                true,
                einwilligungsWortlaut);
        return new AnlassKontaktErgebnis(ergebnis.leadId(), ergebnis.widerrufsToken());
    }
}
