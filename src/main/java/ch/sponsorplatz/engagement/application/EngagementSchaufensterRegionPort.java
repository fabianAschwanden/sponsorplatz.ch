package ch.sponsorplatz.engagement.application;

import java.util.Optional;

public interface EngagementSchaufensterRegionPort {
    Optional<EngagementSchaufensterRegion> findeFreigeschalteteRegion(String code);
}
