package ch.sponsorplatz.anlass.application;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AnlassEngagementPort {

    List<AnlassEngagement> findeFuerVerein(UUID vereinId);

    Optional<AnlassEngagement> findeNachIdFuerVerein(UUID engagementId, UUID vereinId);
}
