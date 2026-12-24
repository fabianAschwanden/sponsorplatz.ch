package ch.sponsorplatz.vorteilsseite.adapter.in.event;

import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungEreignis;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungsBenachrichtigungPort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class VorteilsseiteBeratungMailListener {

    private final VorteilsseiteBeratungsBenachrichtigungPort benachrichtigung;

    public VorteilsseiteBeratungMailListener(VorteilsseiteBeratungsBenachrichtigungPort benachrichtigung) {
        this.benachrichtigung = benachrichtigung;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void nachCommit(VorteilsseiteBeratungEreignis ereignis) {
        benachrichtigung.benachrichtige(ereignis);
    }
}
