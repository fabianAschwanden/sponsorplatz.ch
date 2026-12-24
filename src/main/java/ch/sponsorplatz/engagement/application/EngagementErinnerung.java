package ch.sponsorplatz.engagement.application;

import java.time.LocalDate;
import java.util.UUID;

public record EngagementErinnerung(
        UUID engagementId,
        UUID sponsorId,
        String sponsorSlug,
        String sponsorName,
        String vereinName,
        LocalDate laufzeitBis,
        boolean benachrichtigungGesendet,
        boolean mailGesendet) {
}
