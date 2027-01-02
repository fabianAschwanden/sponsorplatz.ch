package ch.sponsorplatz.organisation;

import ch.sponsorplatz.shared.mail.MailVersand;
import ch.sponsorplatz.shared.mail.MailNachricht;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class OrganisationPruefentscheidMailListener {

    private static final Logger log = LoggerFactory.getLogger(OrganisationPruefentscheidMailListener.class);

    private final MailVersand mailVersand;

    public OrganisationPruefentscheidMailListener(MailVersand mailVersand) {
        this.mailVersand = mailVersand;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void aufPruefentscheid(OrganisationPruefentscheidEvent event) {
        try {
            MailNachricht nachricht = event.angenommen()
                    ? MailNachricht.deutsch(
                            "mail.org.pruefung.betreff", "mail.org.pruefung.angenommen.text",
                            event.organisationName())
                    : MailNachricht.deutsch(
                            "mail.org.pruefung.betreff", "mail.org.pruefung.abgelehnt.text",
                            event.organisationName(), event.ablehnungsgrund());
            mailVersand.sende(event.empfaengerEmail(), nachricht);
        } catch (RuntimeException ex) {
            log.warn("Prüfentscheid-Mail für Organisation {} konnte nicht gesendet werden ({})",
                    event.organisationId(), ex.getClass().getSimpleName());
        }
    }

}
