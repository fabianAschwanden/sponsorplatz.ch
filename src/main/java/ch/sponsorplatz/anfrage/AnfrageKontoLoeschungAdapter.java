package ch.sponsorplatz.anfrage;

import ch.sponsorplatz.benutzer.application.KontoLoeschungBeitrag;
import ch.sponsorplatz.benutzer.KontoLoeschungRegel;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Component
public class AnfrageKontoLoeschungAdapter implements KontoLoeschungBeitrag {

    private final SponsoringAnfrageRepository anfragen;
    private final NachrichtRepository nachrichten;

    public AnfrageKontoLoeschungAdapter(
            SponsoringAnfrageRepository anfragen, NachrichtRepository nachrichten) {
        this.anfragen = anfragen;
        this.nachrichten = nachrichten;
    }

    @Override
    @Transactional
    public void pseudonymisiere(UUID userId, String email, String anzeigename) {
        for (SponsoringAnfrage anfrage : anfragen.findeFuerKontopseudonymisierung(userId, email, anzeigename)) {
            if (gleich(anfrage.getKontaktEmail(), email)) {
                anfrage.setKontaktEmail(null);
            }
            if (gleich(anfrage.getKontaktName(), anzeigename)) {
                anfrage.setKontaktName(KontoLoeschungRegel.PLATZHALTER);
            }
            anfrage.setNachricht(KontoLoeschungRegel.pseudonymisiere(anfrage.getNachricht(), anzeigename, email));
            anfrage.setAntwort(KontoLoeschungRegel.pseudonymisiere(anfrage.getAntwort(), anzeigename, email));
            anfragen.save(anfrage);
        }
        for (Nachricht nachricht : nachrichten.findByAbsenderId(userId)) {
            nachricht.setText(KontoLoeschungRegel.pseudonymisiere(nachricht.getText(), anzeigename, email));
            nachrichten.save(nachricht);
        }
    }

    private boolean gleich(String wert, String personenangabe) {
        return wert != null && personenangabe != null && wert.equalsIgnoreCase(personenangabe);
    }
}
