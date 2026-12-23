package ch.sponsorplatz.pilotanfrage.adapter.in.event;

import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageVormerkMailPort.PilotAnfrageVorgemerktEvent;
import ch.sponsorplatz.shared.mail.MailVersand;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class PilotAnfrageVorgemerktMailListener {

    private static final Logger log = LoggerFactory.getLogger(PilotAnfrageVorgemerktMailListener.class);
    private final MailVersand mailVersand;

    public PilotAnfrageVorgemerktMailListener(MailVersand mailVersand) {
        this.mailVersand = mailVersand;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void nachCommit(PilotAnfrageVorgemerktEvent event) {
        try {
            mailVersand.sendeHtml(event.email(), "Ihre Pilot-Anfrage ist vorgemerkt",
                    "<p>Ihre Pilot-Anfrage ist vorgemerkt. Wir melden uns, sobald Ihre Region freigeschaltet ist.</p>");
        } catch (RuntimeException ex) {
            log.warn("Mail zur vorgemerkten Pilot-Anfrage {} konnte nicht gesendet werden.", event.anfrageId());
        }
    }
}
