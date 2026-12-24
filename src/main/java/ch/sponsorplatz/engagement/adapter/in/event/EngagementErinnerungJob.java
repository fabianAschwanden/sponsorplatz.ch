package ch.sponsorplatz.engagement.adapter.in.event;

import ch.sponsorplatz.engagement.application.EngagementErinnerungService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class EngagementErinnerungJob {

    private final EngagementErinnerungService erinnerungen;

    public EngagementErinnerungJob(EngagementErinnerungService erinnerungen) {
        this.erinnerungen = erinnerungen;
    }

    @Scheduled(
            cron = "${sponsorplatz.engagement.erinnerung.cron:0 0 7 * * *}",
            zone = "Europe/Zurich")
    public void erinnereVorAblauf() {
        erinnerungen.sendeFaelligeErinnerungen();
    }
}
