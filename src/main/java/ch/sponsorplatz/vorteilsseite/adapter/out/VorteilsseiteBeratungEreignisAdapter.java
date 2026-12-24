package ch.sponsorplatz.vorteilsseite.adapter.out;

import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungEreignis;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungEreignisPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class VorteilsseiteBeratungEreignisAdapter implements VorteilsseiteBeratungEreignisPort {

    private final ApplicationEventPublisher ereignisse;

    public VorteilsseiteBeratungEreignisAdapter(ApplicationEventPublisher ereignisse) {
        this.ereignisse = ereignisse;
    }

    @Override
    public void beratungEingegangen(VorteilsseiteBeratungEreignis ereignis) {
        ereignisse.publishEvent(ereignis);
    }
}
