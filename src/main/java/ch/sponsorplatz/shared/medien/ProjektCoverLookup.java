package ch.sponsorplatz.shared.medien;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Liefert Titelbilder öffentlicher Projekte gesammelt für eine Ansicht.
 */
public interface ProjektCoverLookup {

    /**
     * @return Medien-URLs nach Projekt-ID; Projekte ohne öffentlich auslieferbares Cover fehlen.
     */
    Map<UUID, String> findeCoverUrls(Collection<UUID> projektIds);
}
