package ch.sponsorplatz.benutzer;

import ch.sponsorplatz.shared.mail.MailVersand;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class VerifikationsMailListener {

    private static final Logger log = LoggerFactory.getLogger(VerifikationsMailListener.class);

    private final MailVersand mailVersand;

    public VerifikationsMailListener(MailVersand mailVersand) {
        this.mailVersand = mailVersand;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void nachCommit(VerifikationsMailEvent event) {
        try {
            mailVersand.sendeHtml(event.empfaengerEmail(), event.betreff(), event.htmlInhalt());
        } catch (RuntimeException ex) {
            log.warn("Verifizierungs-Mail für Benutzer {} konnte nicht gesendet werden ({}).",
                    event.benutzerId(), ex.getClass().getSimpleName());
        }
    }
}
