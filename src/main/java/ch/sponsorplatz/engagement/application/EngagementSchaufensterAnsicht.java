package ch.sponsorplatz.engagement.application;

import java.util.List;

public record EngagementSchaufensterAnsicht(
        String regionName,
        List<EngagementSchaufensterDatensatz> engagements) {
    public EngagementSchaufensterAnsicht {
        engagements = List.copyOf(engagements);
    }
}
