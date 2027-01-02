package ch.sponsorplatz.anfrage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import ch.sponsorplatz.shared.mail.MailNachricht;
import ch.sponsorplatz.shared.mail.MailVersand;

/**
 * E-Mail-Benachrichtigungen für Sponsoring-Anfragen.
 *
 * <p>
 * Sendet via {@link MailVersand} — die Live-/Test-Modus-Logik und
 * SMTP-Settings (DB &gt; ENV) liegen dort zentral.
 */
@Service
public class BenachrichtigungsService {

    private static final Logger log = LoggerFactory.getLogger(BenachrichtigungsService.class);

    private final MailVersand mailService;
    private final String basisUrl;

    public BenachrichtigungsService(
            MailVersand mailService,
            @Value("${sponsorplatz.basis-url:http://localhost:8080}") String basisUrl) {
        this.mailService = mailService;
        this.basisUrl = basisUrl;
    }

    @Async
    public void benachrichtigeUeberNeueAnfrage(SponsoringAnfrage anfrage, String empfaengerEmail) {
        if (empfaengerEmail == null || empfaengerEmail.isBlank()) {
            log.debug("Keine Empfänger-E-Mail — überspringe Benachrichtigung");
            return;
        }

        MailNachricht nachricht = MailNachricht.deutsch(
                "mail.anfrage.neu.betreff",
                "mail.anfrage.neu.text",
                anfrage.getKontaktName() != null ? anfrage.getKontaktName() : "Unbekannt",
                anfrage.getNachricht());

        try {
            mailService.sende(empfaengerEmail, nachricht);
            log.info("Benachrichtigung für Anfrage {} gesendet", anfrage.getId());
        } catch (MailException ex) {
            log.error("Fehler beim Senden der Benachrichtigung für Anfrage {}", anfrage.getId());
        }
    }

    @Async
    public void benachrichtigeUeberAntwort(SponsoringAnfrage anfrage, String empfaengerEmail) {
        if (empfaengerEmail == null || empfaengerEmail.isBlank()) {
            return;
        }

        MailNachricht nachricht = MailNachricht.deutsch(
                "mail.anfrage.antwort.betreff",
                "mail.anfrage.antwort.text",
                anfrage.getStatus().name())
                .mitAktion("mail.action.anfragen", basisUrl + "/anfragen");

        try {
            mailService.sende(empfaengerEmail, nachricht);
        } catch (MailException ex) {
            log.error("Fehler beim Senden der Antwort-Benachrichtigung für Anfrage {}", anfrage.getId());
        }
    }
}
