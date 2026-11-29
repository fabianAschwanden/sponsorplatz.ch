package ch.sponsorplatz.projekt;

import ch.sponsorplatz.shared.medien.ProjektCoverLookup;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Liefert Projekt-Cover gesammelt und nur für Projekte, die anonym sichtbar sind.
 */
@Component
class MedienAssetProjektCoverLookup implements ProjektCoverLookup {

    private final MedienAssetService medienAssetService;

    MedienAssetProjektCoverLookup(MedienAssetService medienAssetService) {
        this.medienAssetService = medienAssetService;
    }

    @Override
    public Map<UUID, String> findeCoverUrls(Collection<UUID> projektIds) {
        if (projektIds == null || projektIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, String> urls = new LinkedHashMap<>();
        medienAssetService.findeOeffentlicheProjektCovers(projektIds)
                .forEach(asset -> urls.putIfAbsent(asset.getEntityId(), "/medien/" + asset.getId()));
        return Map.copyOf(urls);
    }
}
