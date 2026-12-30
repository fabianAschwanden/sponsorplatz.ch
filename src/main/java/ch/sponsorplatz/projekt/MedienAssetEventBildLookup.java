package ch.sponsorplatz.projekt;

import ch.sponsorplatz.shared.medien.EventBildLookup;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Liefert Anlassbilder gesammelt für das Dashboard. */
@Component
class MedienAssetEventBildLookup implements EventBildLookup {

    private final MedienAssetService medienAssetService;

    MedienAssetEventBildLookup(MedienAssetService medienAssetService) {
        this.medienAssetService = medienAssetService;
    }

    @Override
    public Map<UUID, String> findeBildUrls(Collection<UUID> eventIds) {
        if (eventIds == null || eventIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, String> urls = new LinkedHashMap<>();
        medienAssetService.findeEventBilder(eventIds)
                .forEach(asset -> urls.putIfAbsent(asset.getEntityId(), "/medien/" + asset.getId()));
        return Map.copyOf(urls);
    }
}
