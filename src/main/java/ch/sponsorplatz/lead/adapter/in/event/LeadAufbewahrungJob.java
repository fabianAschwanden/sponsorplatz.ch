package ch.sponsorplatz.lead.adapter.in.event;

import ch.sponsorplatz.lead.application.LeadAufbewahrungService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class LeadAufbewahrungJob {

    private static final Logger log = LoggerFactory.getLogger(LeadAufbewahrungJob.class);

    private final LeadAufbewahrungService aufbewahrung;

    public LeadAufbewahrungJob(LeadAufbewahrungService aufbewahrung) {
        this.aufbewahrung = aufbewahrung;
    }

    @Scheduled(
            cron = "${sponsorplatz.aufbewahrung.cron:0 0 3 * * *}",
            zone = "Europe/Zurich")
    public void bereinigeAbgelaufeneKontakte() {
        try {
            log.info("Aufbewahrung Beratungsanfragen: {} Einträge gelöscht",
                    aufbewahrung.bereinigeAbgelaufeneKontakte());
        } catch (RuntimeException e) {
            log.error("Bereinigung der Beratungsanfragen fehlgeschlagen", e);
            throw e;
        }
    }
}
