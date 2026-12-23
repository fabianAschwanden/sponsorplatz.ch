package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageVormerkMailPort;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageVormerkMailPort.PilotAnfrageVorgemerktEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class PilotAnfrageVormerkMailAdapter implements PilotAnfrageVormerkMailPort {

    private final ApplicationEventPublisher eventPublisher;

    public PilotAnfrageVormerkMailAdapter(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    @Override
    public void publiziere(PilotAnfrageVorgemerktEvent event) {
        eventPublisher.publishEvent(event);
    }
}
