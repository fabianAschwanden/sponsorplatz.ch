package ch.sponsorplatz.lead.adapter.in.event;

import ch.sponsorplatz.lead.application.LeadAufbewahrungService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class LeadAufbewahrungJob {

    private final LeadAufbewahrungService aufbewahrung;

    public LeadAufbewahrungJob(LeadAufbewahrungService aufbewahrung) {
        this.aufbewahrung = aufbewahrung;
    }

    @Scheduled(
            cron = "${sponsorplatz.lead.aufbewahrung.cron:0 0 3 * * *}",
            zone = "Europe/Zurich")
    public void bereinigeAbgelaufeneKontakte() {
        aufbewahrung.bereinigeAbgelaufeneKontakte();
    }
}
