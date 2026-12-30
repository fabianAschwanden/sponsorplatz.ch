package ch.sponsorplatz.shared.medien;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Liefert Anlassbilder gesammelt für eine Ansicht. */
public interface EventBildLookup {

    Map<UUID, String> findeBildUrls(Collection<UUID> eventIds);
}
