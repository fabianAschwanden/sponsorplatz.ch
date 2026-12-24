package ch.sponsorplatz.pilotanfrage.adapter.in.event;

import ch.sponsorplatz.pilotanfrage.application.PilotEinladungService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PilotEinladungCleanupJob {

    private final PilotEinladungService einladungen;

    public PilotEinladungCleanupJob(PilotEinladungService einladungen) {
        this.einladungen = einladungen;
    }

    @Scheduled(cron = "0 0 * * * *")
    public void bereinigeAbgelaufeneEinladungen() {
        einladungen.bereinigeAbgelaufene();
    }
}
