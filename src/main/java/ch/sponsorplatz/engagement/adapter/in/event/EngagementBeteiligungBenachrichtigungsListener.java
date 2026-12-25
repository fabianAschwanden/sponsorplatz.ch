package ch.sponsorplatz.engagement.adapter.in.event;

import ch.sponsorplatz.engagement.application.EngagementBeteiligungBenachrichtigungPort;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungBenachrichtigungsereignis;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class EngagementBeteiligungBenachrichtigungsListener {

    private final EngagementBeteiligungBenachrichtigungPort benachrichtigungen;

    public EngagementBeteiligungBenachrichtigungsListener(
            EngagementBeteiligungBenachrichtigungPort benachrichtigungen) {
        this.benachrichtigungen = benachrichtigungen;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void nachCommit(EngagementBeteiligungBenachrichtigungsereignis ereignis) {
        if (ereignis.art() == EngagementBeteiligungBenachrichtigungsereignis.Art.EINLADUNG) {
            benachrichtigungen.meldeEinladung(ereignis.beteiligungId(), ereignis.empfaengerOrganisationId());
            return;
        }
        benachrichtigungen.meldeEntscheid(
                ereignis.beteiligungId(),
                ereignis.empfaengerOrganisationId(),
                ereignis.art() == EngagementBeteiligungBenachrichtigungsereignis.Art.ZUSAGE);
    }
}
