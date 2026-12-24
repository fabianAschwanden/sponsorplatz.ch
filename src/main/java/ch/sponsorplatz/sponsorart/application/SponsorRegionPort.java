package ch.sponsorplatz.sponsorart.application;

import java.util.List;
import java.util.UUID;

public interface SponsorRegionPort {

    List<RegionDaten> alleRegionen();

    record RegionDaten(UUID id, String code, String name) {
    }
}
