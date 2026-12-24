package ch.sponsorplatz.vorteilsseite.adapter.out;

import ch.sponsorplatz.lead.application.LeadEingangPort;
import ch.sponsorplatz.lead.application.LeadEingabe;
import ch.sponsorplatz.lead.domain.LeadQuelle;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungsLeadErgebnis;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungsLeadPort;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class VorteilsseiteBeratungsLeadAdapter implements VorteilsseiteBeratungsLeadPort {

    private final LeadEingangPort leadEingang;

    public VorteilsseiteBeratungsLeadAdapter(LeadEingangPort leadEingang) {
        this.leadEingang = leadEingang;
    }

    @Override
    public VorteilsseiteBeratungsLeadErgebnis legeKontaktAn(
            UUID partnerId,
            UUID vorteilsseiteId,
            String vorname,
            String nachname,
            String telefon,
            String email,
            String einwilligungsWortlaut) {
        var ergebnis = leadEingang.legeKontaktAn(
                new LeadEingabe(
                        partnerId,
                        LeadQuelle.VORTEILSSEITE,
                        "VORTEILSSEITE",
                        vorteilsseiteId,
                        vorname,
                        nachname,
                        telefon,
                        email),
                true,
                einwilligungsWortlaut);
        return new VorteilsseiteBeratungsLeadErgebnis(ergebnis.leadId(), ergebnis.widerrufsToken());
    }
}
