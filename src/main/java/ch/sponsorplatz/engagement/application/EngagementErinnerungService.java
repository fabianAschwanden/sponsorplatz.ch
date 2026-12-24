package ch.sponsorplatz.engagement.application;

import ch.sponsorplatz.engagement.domain.ErinnerungsFenster;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
public class EngagementErinnerungService {

    private static final Logger log = LoggerFactory.getLogger(EngagementErinnerungService.class);
    private static final ZoneId ZEITZONE = ZoneId.of("Europe/Zurich");
    private static final Duration MAIL_RESERVIERUNG = Duration.ofHours(23);

    private final EngagementErinnerungAblage ablage;
    private final EngagementErinnerungEmpfaengerPort empfaengerPort;
    private final EngagementErinnerungMailPort mailPort;
    private final Clock clock;
    private final EngagementErinnerungEinstellungen einstellungen;

    public EngagementErinnerungService(
            EngagementErinnerungAblage ablage,
            EngagementErinnerungEmpfaengerPort empfaengerPort,
            EngagementErinnerungMailPort mailPort,
            Clock clock,
            EngagementErinnerungEinstellungen einstellungen) {
        this.ablage = ablage;
        this.empfaengerPort = empfaengerPort;
        this.mailPort = mailPort;
        this.clock = clock;
        this.einstellungen = einstellungen;
    }

    public void sendeFaelligeErinnerungen() {
        LocalDate heute = LocalDate.now(clock.withZone(ZEITZONE));
        Instant jetzt = clock.instant();
        int vorlaufTage = einstellungen.vorlaufTage();
        List<EngagementErinnerung> faellige = ablage.findeFaellige(heute, heute.plusDays(vorlaufTage));

        for (EngagementErinnerung engagement : faellige) {
            if (!ErinnerungsFenster.istFaellig(engagement.laufzeitBis(), heute, vorlaufTage, false)) {
                continue;
            }

            String link = engagementLink(engagement);
            if (!engagement.benachrichtigungGesendet()) {
                ablage.benachrichtigeEinmal(engagement, link, jetzt);
            }
            if (engagement.mailGesendet()) {
                continue;
            }

            versendeMailWennOffen(engagement, link, jetzt);
        }
    }

    private void versendeMailWennOffen(EngagementErinnerung engagement, String link, Instant jetzt) {
        UUID token = UUID.randomUUID();
        if (ablage.reserviereMailVersand(
                engagement.engagementId(), token, jetzt, jetzt.plus(MAIL_RESERVIERUNG)).isEmpty()) {
            return;
        }

        int gesendeteMails = 0;
        int fehlgeschlageneMails = 0;
        try {
            for (ErinnerungEmpfaenger empfaenger
                    : empfaengerPort.findeBearbeitungsberechtigte(engagement.sponsorId())) {
                try {
                    mailPort.sendeErinnerung(engagement, empfaenger, link);
                    gesendeteMails++;
                } catch (RuntimeException ignored) {
                    fehlgeschlageneMails++;
                }
            }
            if (fehlgeschlageneMails > 0) {
                log.warn("Bei der Erinnerungsmail für Engagement {} schlugen {} Empfänger fehl.",
                        engagement.engagementId(), fehlgeschlageneMails);
            }
            if (gesendeteMails == 0) {
                ablage.loeseMailReservierung(engagement.engagementId(), token);
                return;
            }
            if (!ablage.markiereMailGesendet(engagement.engagementId(), token, clock.instant())) {
                throw new IllegalStateException("Der Mail-Versandanspruch ist nicht mehr gültig.");
            }
        } catch (RuntimeException ex) {
            ablage.loeseMailReservierung(engagement.engagementId(), token);
            log.error("Erinnerungsmail für Engagement {} nach {} angenommenen Mails fehlgeschlagen.",
                    engagement.engagementId(), gesendeteMails);
        }
    }

    private String engagementLink(EngagementErinnerung engagement) {
        String basisUrl = einstellungen.basisUrl();
        String basis = basisUrl.endsWith("/") ? basisUrl.substring(0, basisUrl.length() - 1) : basisUrl;
        return basis + "/organisationen/" + engagement.sponsorSlug()
                + "/engagements/" + engagement.engagementId();
    }
}
