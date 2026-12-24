package ch.sponsorplatz.benutzer.application;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Anwendungsport für exportierbare Datenbeiträge weiterer Fachbereiche. */
public interface DatenExportBeitrag {

    Map<String, Object> exportiere(UUID userId, String email, List<UUID> organisationsIds);
}
