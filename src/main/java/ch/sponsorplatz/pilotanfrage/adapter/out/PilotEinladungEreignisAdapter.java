package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.pilotanfrage.application.PilotEinladungEreignisPort;
import ch.sponsorplatz.pilotanfrage.application.PilotEinladungMailEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class PilotEinladungEreignisAdapter implements PilotEinladungEreignisPort {

    private final ApplicationEventPublisher eventPublisher;

    public PilotEinladungEreignisAdapter(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    @Override
    public void publiziere(PilotEinladungMailEvent ereignis) {
        eventPublisher.publishEvent(ereignis);
    }
}
