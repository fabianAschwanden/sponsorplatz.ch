package ch.sponsorplatz.sponsorart.adapter.out;

import ch.sponsorplatz.region.application.RegionDaten;
import ch.sponsorplatz.region.application.RegionSpeicherPort;
import ch.sponsorplatz.sponsorart.application.SponsorRegionPort;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class RegionSponsorArtAdapter implements SponsorRegionPort {

    private final RegionSpeicherPort regionen;

    public RegionSponsorArtAdapter(RegionSpeicherPort regionen) {
        this.regionen = regionen;
    }

    @Override
    public List<RegionDaten> alleRegionen() {
        return regionen.alleRegionen().stream()
                .map(region -> new RegionDaten(region.id(), region.code(), region.name()))
                .toList();
    }
}
