package ch.sponsorplatz.engagement.application;

import ch.sponsorplatz.engagement.domain.EngagementGegenleistung;

import java.util.List;
import java.util.UUID;

public interface EngagementGegenleistungQuelle {

    List<EngagementGegenleistung> kopiereFuerPaket(UUID paketId);
}
