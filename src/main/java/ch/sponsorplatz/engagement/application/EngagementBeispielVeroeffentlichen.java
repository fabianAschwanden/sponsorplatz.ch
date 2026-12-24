package ch.sponsorplatz.engagement.application;

import ch.sponsorplatz.engagement.domain.Engagement;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;

@Service
public class EngagementBeispielVeroeffentlichen {

    private final EngagementAblage ablage;
    private final Clock clock;

    public EngagementBeispielVeroeffentlichen(EngagementAblage ablage, Clock clock) {
        this.ablage = ablage;
        this.clock = clock;
    }

    @Transactional
    public void veroeffentlicheWennBeispiel(UUID engagementId) {
        var ansicht = ablage.findeNachId(engagementId)
                .orElseThrow(() -> new IllegalArgumentException("Engagement nicht gefunden."));
        if (!ansicht.vereinBeispiel() || !ansicht.sponsorBeispiel()) {
            throw new IllegalArgumentException("Nur Engagements mit Beispieldaten können so veröffentlicht werden.");
        }
        Engagement engagement = ablage.findeDomainNachId(engagementId)
                .orElseThrow(() -> new IllegalArgumentException("Engagement nicht gefunden."));
        ablage.aktualisiere(engagement.mitVeroeffentlichung(true, clock.instant()));
    }
}
