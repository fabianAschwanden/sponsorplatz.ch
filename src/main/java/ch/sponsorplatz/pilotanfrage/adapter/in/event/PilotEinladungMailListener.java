package ch.sponsorplatz.pilotanfrage.adapter.in.event;

import ch.sponsorplatz.pilotanfrage.application.PilotEinladungMailEvent;
import ch.sponsorplatz.pilotanfrage.application.PilotEinladungMailPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class PilotEinladungMailListener {

    private static final Logger log = LoggerFactory.getLogger(PilotEinladungMailListener.class);

    private final PilotEinladungMailPort mailPort;

    public PilotEinladungMailListener(PilotEinladungMailPort mailPort) {
        this.mailPort = mailPort;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void nachCommit(PilotEinladungMailEvent ereignis) {
        try {
            mailPort.sendeEinladung(ereignis);
        } catch (RuntimeException ex) {
            log.warn("Einladungs-Mail {} konnte nicht gesendet werden ({}).",
                    ereignis.einladungId(), ex.getClass().getSimpleName());
        }
    }
}
