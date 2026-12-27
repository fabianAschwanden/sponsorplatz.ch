package ch.sponsorplatz.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class AuditAufbewahrungJob {

    private static final Logger log = LoggerFactory.getLogger(AuditAufbewahrungJob.class);

    private final AuditAufbewahrungService aufbewahrung;

    public AuditAufbewahrungJob(AuditAufbewahrungService aufbewahrung) {
        this.aufbewahrung = aufbewahrung;
    }

    @Scheduled(cron = "${sponsorplatz.aufbewahrung.cron:0 0 3 * * *}", zone = "Europe/Zurich")
    public void bereinigeAbgelaufeneEintraege() {
        log.info("Aufbewahrung Audit-Protokoll: {} Einträge gelöscht",
                aufbewahrung.bereinigeAbgelaufeneEintraege());
    }
}
