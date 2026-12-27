package ch.sponsorplatz.pilotanfrage.adapter.in.event;

import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageAufbewahrungService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PilotAnfrageAufbewahrungJob {

    private static final Logger log = LoggerFactory.getLogger(PilotAnfrageAufbewahrungJob.class);

    private final PilotAnfrageAufbewahrungService aufbewahrung;

    public PilotAnfrageAufbewahrungJob(PilotAnfrageAufbewahrungService aufbewahrung) {
        this.aufbewahrung = aufbewahrung;
    }

    @Scheduled(cron = "${sponsorplatz.aufbewahrung.cron:0 0 3 * * *}", zone = "Europe/Zurich")
    public void bereinigeAbgelaufeneAnfragen() {
        try {
            log.info("Aufbewahrung Pilot-Anfragen: {} Einträge gelöscht",
                    aufbewahrung.bereinigeAbgeschlosseneAnfragen());
        } catch (RuntimeException e) {
            log.error("Bereinigung der Pilot-Anfragen fehlgeschlagen", e);
            throw e;
        }
    }
}
