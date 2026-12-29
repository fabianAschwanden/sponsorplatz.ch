package ch.sponsorplatz.vorteilsseite.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

@Service
public class VorteilsseiteBeratungService {

    private final VorteilsseiteService vorteilsseiten;
    private final VorteilsseiteBeratungsDrosselungPort drosselung;
    private final VorteilsseiteBeratungsLeadPort leads;
    private final VorteilsseiteBeratungEreignisPort ereignisse;
    private final VorteilsseiteBeratungsWortlautPort wortlaut;
    private final VorteilsseiteEinwilligungsKennungPort kennungen;

    public VorteilsseiteBeratungService(
            VorteilsseiteService vorteilsseiten,
            VorteilsseiteBeratungsDrosselungPort drosselung,
            VorteilsseiteBeratungsLeadPort leads,
            VorteilsseiteBeratungEreignisPort ereignisse,
            VorteilsseiteBeratungsWortlautPort wortlaut,
            VorteilsseiteEinwilligungsKennungPort kennungen) {
        this.vorteilsseiten = vorteilsseiten;
        this.drosselung = drosselung;
        this.leads = leads;
        this.ereignisse = ereignisse;
        this.wortlaut = wortlaut;
        this.kennungen = kennungen;
    }

    @Transactional
    public Optional<VorteilsseiteBeratungsAnzeige> findeEinwilligungsAnzeige(String kurzlink, Locale sprache) {
        return vorteilsseiten.findeOeffentlicheBeratungsDaten(kurzlink)
                .map(daten -> einwilligungsAnzeige(daten, sprache));
    }

    @Transactional
    public Optional<VorteilsseiteBeratungsLeadErgebnis> absenden(
            String kurzlink,
            String vorname,
            String nachname,
            String telefon,
            String email,
            boolean einwilligung,
            String angezeigteKennung,
            Locale sprache) {
        VorteilsseiteBeratungsDaten seite = vorteilsseiten.findeOeffentlicheBeratungsDaten(kurzlink)
                .orElseThrow(VorteilsseiteNichtGefundenException::new);
        if (!einwilligung) {
            throw new IllegalArgumentException("Eine ausdrückliche Einwilligung ist erforderlich.");
        }

        VorteilsseiteBeratungsAnzeige aktuelleEinwilligung = einwilligungsAnzeige(seite, sprache);
        if (!Objects.equals(angezeigteKennung, aktuelleEinwilligung.kennung())) {
            return Optional.empty();
        }
        VorteilsseiteBeratungsLeadErgebnis ergebnis = leads.legeKontaktAn(
                seite.partnerId(),
                seite.vorteilsseiteId(),
                vorname.strip(),
                nachname.strip(),
                leereAlsNull(telefon),
                leereAlsNull(email),
                aktuelleEinwilligung.wortlaut());
        ereignisse.beratungEingegangen(new VorteilsseiteBeratungEreignis(
                ergebnis.leadId(),
                seite.partnerId(),
                seite.partnerSlug(),
                seite.vereinName(),
                leereAlsNull(email),
                ergebnis.widerrufsToken()));
        return Optional.of(ergebnis);
    }

    public boolean pruefeDrosselung(String kurzlink, String clientAdresse) {
        vorteilsseiten.findeOeffentlicheBeratungsDaten(kurzlink)
                .orElseThrow(VorteilsseiteNichtGefundenException::new);
        return drosselung.erfasseEingabe(clientAdresse);
    }

    private VorteilsseiteBeratungsAnzeige einwilligungsAnzeige(
            VorteilsseiteBeratungsDaten seite, Locale sprache) {
        String text = wortlaut.einwilligungsWortlaut(seite.vereinName(), seite.partnerName(), sprache);
        String kennung = kennungen.berechne(
                "VORTEILSSEITE",
                seite.vorteilsseiteId().toString(),
                seite.vereinId().toString(),
                seite.vereinName(),
                seite.partnerId().toString(),
                seite.partnerName(),
                seite.partnerSlug(),
                sprache.toLanguageTag(),
                text);
        return new VorteilsseiteBeratungsAnzeige(text, kennung);
    }

    private static String leereAlsNull(String wert) {
        return wert == null || wert.isBlank() ? null : wert.strip();
    }
}
