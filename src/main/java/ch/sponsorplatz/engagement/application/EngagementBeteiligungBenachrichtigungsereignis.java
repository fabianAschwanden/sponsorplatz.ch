package ch.sponsorplatz.engagement.application;

import java.util.UUID;

public record EngagementBeteiligungBenachrichtigungsereignis(
        Art art, UUID beteiligungId, UUID empfaengerOrganisationId) {

    public enum Art {
        EINLADUNG,
        ZUSAGE,
        ABSAGE
    }
}
