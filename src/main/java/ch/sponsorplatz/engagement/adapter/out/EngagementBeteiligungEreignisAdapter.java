package ch.sponsorplatz.engagement.adapter.out;

import ch.sponsorplatz.engagement.application.EngagementBeteiligungBenachrichtigungsereignis;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungEreignisPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class EngagementBeteiligungEreignisAdapter implements EngagementBeteiligungEreignisPort {

    private final ApplicationEventPublisher ereignisse;

    public EngagementBeteiligungEreignisAdapter(ApplicationEventPublisher ereignisse) {
        this.ereignisse = ereignisse;
    }

    @Override
    public void publiziere(EngagementBeteiligungBenachrichtigungsereignis ereignis) {
        ereignisse.publishEvent(ereignis);
    }
}
