package ch.sponsorplatz.ops;
import ch.sponsorplatz.shared.mail.MailVersand;
import ch.sponsorplatz.shared.mail.MailNachricht;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;

/**
 * Geplanter Schwellen-Check + Mail-Alert für Plattform-Admin.
 *
 * <p>Cron: alle 15 Minuten. Prüft Heap-Auslastung, CPU und neue Errors seit
 * letztem Tick und alarmiert den konfigurierten Test-Empfänger.
 *
 * <p>Throttling: Pro Schwellen-Typ wird höchstens alle 60 Minuten gemailt
 * (verhindert Mail-Sturm bei dauerhaft erhöhtem Heap).
 *
 * <p>Konfigurierbare Schwellen:
 * <pre>
 *   sponsorplatz.alerts.heap-prozent=85
 *   sponsorplatz.alerts.cpu-prozent=85
 *   sponsorplatz.alerts.error-grenze=5
 *   sponsorplatz.alerts.min-pause-minuten=60
 * </pre>
 */
@Component
public class OpsAlertJob {

    private static final Logger log = LoggerFactory.getLogger(OpsAlertJob.class);

    private final SystemSnapshotService snapshotService;
    private final MailVersand mailService;
    private final String basisUrl;

    private final double heapGrenze;
    private final double cpuGrenze;
    private final int errorGrenze;
    private final long minPauseMinuten;

    private final Map<String, Instant> letzterAlert = new LinkedHashMap<>();
    private int errorAnzahlBeimLetztenTick = 0;

    public OpsAlertJob(SystemSnapshotService snapshotService,
                       MailVersand mailService,
                       @Value("${sponsorplatz.basis-url:http://localhost:8080}") String basisUrl,
                       @Value("${sponsorplatz.alerts.heap-prozent:85}") double heapGrenze,
                       @Value("${sponsorplatz.alerts.cpu-prozent:85}") double cpuGrenze,
                       @Value("${sponsorplatz.alerts.error-grenze:5}") int errorGrenze,
                       @Value("${sponsorplatz.alerts.min-pause-minuten:60}") long minPauseMinuten) {
        this.snapshotService = snapshotService;
        this.mailService = mailService;
        this.basisUrl = basisUrl;
        this.heapGrenze = heapGrenze;
        this.cpuGrenze = cpuGrenze;
        this.errorGrenze = errorGrenze;
        this.minPauseMinuten = minPauseMinuten;
    }

    @Scheduled(cron = "${sponsorplatz.alerts.cron:0 */15 * * * *}")
    public void pruefeUndAlarmiere() {
        try {
            SystemSnapshotView snap = snapshotService.snapshot(5);

            if (snap.heap().prozent() > heapGrenze) {
                vielleichtAlarmieren("heap",
                        "mail.ops.heap.betreff", List.of(),
                        "mail.ops.heap.text",
                        List.of(snap.heap().prozent(), heapGrenze, snap.heap().usedMb(), snap.heap().maxMb()));
            }

            if (snap.cpu().processProzent() > cpuGrenze) {
                vielleichtAlarmieren("cpu",
                        "mail.ops.cpu.betreff", List.of(),
                        "mail.ops.cpu.text",
                        List.of(snap.cpu().processProzent(), cpuGrenze, snap.cpu().load1m()));
            }

            int neueErrors = snap.errorAnzahlTotal() - errorAnzahlBeimLetztenTick;
            errorAnzahlBeimLetztenTick = snap.errorAnzahlTotal();
            if (neueErrors >= errorGrenze) {
                String details = snap.recentErrors().stream()
                        .limit(3)
                        .map(e -> "  • [" + e.level() + "] " + e.message())
                        .reduce("", (a, b) -> a + b + "\n");
                vielleichtAlarmieren("errors",
                        "mail.ops.errors.betreff", List.of(),
                        "mail.ops.errors.text", List.of(neueErrors, details));
            }
        } catch (RuntimeException e) {
            log.warn("Ops-Alert-Job fehlgeschlagen: {}", e.getMessage(), e);
        }
    }

    private void vielleichtAlarmieren(
            String typ, String betreffSchluessel, List<?> betreffArgumente,
            String textSchluessel, List<?> textArgumente) {
        Instant zuletzt = letzterAlert.get(typ);
        if (zuletzt != null && zuletzt.isAfter(Instant.now().minus(minPauseMinuten, ChronoUnit.MINUTES))) {
            log.debug("Alert '{}' geblockt — letzter Alarm {} (min-pause {} min)", typ, zuletzt, minPauseMinuten);
            return;
        }
        String empfaenger = mailService.effektiverTestEmpfaenger();
        if (empfaenger == null || empfaenger.isBlank()) {
            log.warn("Alert '{}' nicht gesendet — kein Test-Empfänger konfiguriert.", typ);
            return;
        }
        try {
            MailNachricht nachricht = MailNachricht.mitArgumenten(
                    betreffSchluessel,
                    betreffArgumente,
                    textSchluessel,
                    textArgumente,
                    Locale.forLanguageTag("de-CH"))
                    .mitAktion("mail.ops.dashboard", basisUrl + "/admin/system");
            mailService.sende(empfaenger, nachricht);
            letzterAlert.put(typ, Instant.now());
            log.info("Ops-Alert '{}' gesendet", typ);
        } catch (RuntimeException e) {
            log.warn("Ops-Alert '{}' konnte nicht gesendet werden: {}", typ, e.getMessage(), e);
        }
    }
}
