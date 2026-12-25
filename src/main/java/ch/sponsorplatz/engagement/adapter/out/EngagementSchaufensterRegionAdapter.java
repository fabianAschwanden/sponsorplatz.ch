package ch.sponsorplatz.engagement.adapter.out;

import ch.sponsorplatz.engagement.application.EngagementSchaufensterPlzBereich;
import ch.sponsorplatz.engagement.application.EngagementSchaufensterRegion;
import ch.sponsorplatz.engagement.application.EngagementSchaufensterRegionPort;
import ch.sponsorplatz.region.application.StufenPruefung;
import ch.sponsorplatz.region.domain.Stufe;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class EngagementSchaufensterRegionAdapter implements EngagementSchaufensterRegionPort {

    private final StufenPruefung stufenPruefung;

    public EngagementSchaufensterRegionAdapter(StufenPruefung stufenPruefung) {
        this.stufenPruefung = stufenPruefung;
    }

    @Override
    public Optional<EngagementSchaufensterRegion> findeFreigeschalteteRegion(String code) {
        return stufenPruefung.findeFreigeschalteteRegionen(Stufe.UMFELD).stream()
                .filter(region -> region.code().equals(code))
                .findFirst()
                .map(region -> new EngagementSchaufensterRegion(
                        region.name(),
                        region.plzBereiche().stream()
                                .map(bereich -> new EngagementSchaufensterPlzBereich(
                                        bereich.von(), bereich.bis()))
                                .toList()));
    }
}
