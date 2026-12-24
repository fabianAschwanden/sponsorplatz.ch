package ch.sponsorplatz.engagement.application;

import ch.sponsorplatz.engagement.domain.Engagement;
import ch.sponsorplatz.engagement.domain.EngagementStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class EngagementAnlegen {

    private final EngagementAblage ablage;
    private final EngagementGegenleistungQuelle gegenleistungQuelle;
    private final Clock clock;

    public EngagementAnlegen(EngagementAblage ablage,
                             EngagementGegenleistungQuelle gegenleistungQuelle,
                             Clock clock) {
        this.ablage = ablage;
        this.gegenleistungQuelle = gegenleistungQuelle;
        this.clock = clock;
    }

    @Transactional
    public UUID anlegen(EngagementEingabe eingabe) {
        var vorhandenesId = ablage.findeIdNachAnfrage(eingabe.anfrageId());
        if (vorhandenesId.isPresent()) {
            return vorhandenesId.get();
        }

        Instant jetzt = Instant.now(clock);
        List<ch.sponsorplatz.engagement.domain.EngagementGegenleistung> gegenleistungen =
                gegenleistungQuelle.kopiereFuerPaket(eingabe.paketId());
        Engagement engagement = new Engagement(
                UUID.randomUUID(), eingabe.anfrageId(), eingabe.vereinId(), eingabe.sponsorId(),
                eingabe.paketId(), eingabe.laufzeitVon(), eingabe.laufzeitBis(), eingabe.betragChf(),
                EngagementStatus.ZUGESAGT, false, jetzt, jetzt, gegenleistungen);
        return ablage.speichere(engagement).id();
    }
}
