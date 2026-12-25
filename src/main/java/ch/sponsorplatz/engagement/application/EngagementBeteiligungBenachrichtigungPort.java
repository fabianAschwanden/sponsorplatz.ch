package ch.sponsorplatz.engagement.application;

import java.util.UUID;

public interface EngagementBeteiligungBenachrichtigungPort {

    void meldeEinladung(UUID beteiligungId, UUID sponsorId);

    void meldeEntscheid(UUID beteiligungId, UUID vereinId, boolean zugesagt);
}
