package ch.sponsorplatz.vorteilsseite.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VorteilsseiteBeratungService {

    private final VorteilsseiteService vorteilsseiten;
    private final VorteilsseiteBeratungsDrosselungPort drosselung;
    private final VorteilsseiteBeratungsLeadPort leads;
    private final VorteilsseiteBeratungEreignisPort ereignisse;
    private final VorteilsseiteBeratungsWortlautPort wortlaut;

    public VorteilsseiteBeratungService(
            VorteilsseiteService vorteilsseiten,
            VorteilsseiteBeratungsDrosselungPort drosselung,
            VorteilsseiteBeratungsLeadPort leads,
            VorteilsseiteBeratungEreignisPort ereignisse,
            VorteilsseiteBeratungsWortlautPort wortlaut) {
        this.vorteilsseiten = vorteilsseiten;
        this.drosselung = drosselung;
        this.leads = leads;
        this.ereignisse = ereignisse;
        this.wortlaut = wortlaut;
    }

    @Transactional
    public VorteilsseiteBeratungsLeadErgebnis absenden(
            String kurzlink,
            String vorname,
            String nachname,
            String telefon,
            String email,
            boolean einwilligung) {
        VorteilsseiteBeratungsDaten seite = vorteilsseiten.findeOeffentlicheBeratungsDaten(kurzlink)
                .orElseThrow(VorteilsseiteNichtGefundenException::new);
        if (!einwilligung) {
            throw new IllegalArgumentException("Eine ausdrückliche Einwilligung ist erforderlich.");
        }

        String einwilligungsWortlaut = wortlaut.einwilligungsWortlaut(seite.vereinName());
        VorteilsseiteBeratungsLeadErgebnis ergebnis = leads.legeKontaktAn(
                seite.partnerId(),
                seite.vorteilsseiteId(),
                vorname.strip(),
                nachname.strip(),
                leereAlsNull(telefon),
                leereAlsNull(email),
                einwilligungsWortlaut);
        ereignisse.beratungEingegangen(new VorteilsseiteBeratungEreignis(
                ergebnis.leadId(),
                seite.partnerId(),
                seite.partnerSlug(),
                seite.vereinName(),
                leereAlsNull(email),
                ergebnis.widerrufsToken()));
        return ergebnis;
    }

    public boolean pruefeDrosselung(String kurzlink, String clientAdresse) {
        vorteilsseiten.findeOeffentlicheBeratungsDaten(kurzlink)
                .orElseThrow(VorteilsseiteNichtGefundenException::new);
        return drosselung.erfasseEingabe(clientAdresse);
    }

    public String einwilligungsWortlaut(String vereinName) {
        return wortlaut.einwilligungsWortlaut(vereinName);
    }

    private static String leereAlsNull(String wert) {
        return wert == null || wert.isBlank() ? null : wert.strip();
    }
}
