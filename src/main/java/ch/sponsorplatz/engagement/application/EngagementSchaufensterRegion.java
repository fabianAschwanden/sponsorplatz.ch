package ch.sponsorplatz.engagement.application;

import java.util.List;

public record EngagementSchaufensterRegion(
        String name,
        List<EngagementSchaufensterPlzBereich> plzBereiche) {
    public EngagementSchaufensterRegion {
        plzBereiche = List.copyOf(plzBereiche);
    }

    public boolean umfasst(String plz) {
        return plzBereiche.stream().anyMatch(bereich -> bereich.umfasst(plz));
    }
}
