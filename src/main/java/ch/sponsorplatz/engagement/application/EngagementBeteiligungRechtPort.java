package ch.sponsorplatz.engagement.application;

import java.util.UUID;

public interface EngagementBeteiligungRechtPort {

    boolean kannBearbeiten(String email, UUID organisationId);
}
