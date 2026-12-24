package ch.sponsorplatz.audit;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.application.DatenExportBeitrag;
import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import ch.sponsorplatz.projekt.WatchlistRepository;

/**
 * DSG-konformer Datenexport: Gibt alle gespeicherten Daten eines Users als Map
 * zurück
 * (JSON-serialisierbar für Download).
 */
@Service
@Transactional(readOnly = true)
public class DatenExportService implements ch.sponsorplatz.benutzer.BenutzerDatenExport {

    private final AppUserRepository appUserRepository;
    private final MitgliedschaftRepository mitgliedschaftRepository;
    private final WatchlistRepository watchlistRepository;
    private final List<DatenExportBeitrag> beitraege;

    public DatenExportService(AppUserRepository appUserRepository,
            MitgliedschaftRepository mitgliedschaftRepository,
            WatchlistRepository watchlistRepository,
            List<DatenExportBeitrag> beitraege) {
        this.appUserRepository = appUserRepository;
        this.mitgliedschaftRepository = mitgliedschaftRepository;
        this.watchlistRepository = watchlistRepository;
        this.beitraege = beitraege;
    }

    public Map<String, Object> exportiere(UUID userId) {
        Map<String, Object> export = new LinkedHashMap<>();
        AppUser user = appUserRepository.findById(userId).orElse(null);
        export.put("benutzer", user == null ? Map.of() : benutzerDaten(user));
        List<ch.sponsorplatz.organisation.Mitgliedschaft> mitgliedschaften =
                mitgliedschaftRepository.findByUserId(userId);
        export.put("mitgliedschaften", mitgliedschaftDaten(mitgliedschaften));
        export.put("projekt/watchlist", watchlistDaten(userId));
        export.put("anfragen", List.of());
        export.put("nachrichten", List.of());
        export.put("einwilligungen", List.of());
        List<UUID> organisationsIds = mitgliedschaften.stream()
                .map(m -> m.getOrg().getId()).distinct().toList();
        String email = user == null ? null : user.getEmail();
        for (DatenExportBeitrag beitrag : beitraege) {
            export.putAll(beitrag.exportiere(userId, email, organisationsIds));
        }
        export.put("exportiertAm", java.time.Instant.now().toString());
        return export;
    }

    private Map<String, Object> benutzerDaten(AppUser user) {
        Map<String, Object> daten = new LinkedHashMap<>();
        daten.put("id", user.getId().toString());
        daten.put("email", user.getEmail());
        daten.put("anzeigename", user.getAnzeigename());
        daten.put("platformRolle", user.getPlatformRolle() != null ? user.getPlatformRolle().name() : "KEINE");
        daten.put("emailVerifiziert", user.isEmailVerifiziert());
        daten.put("registriertAm", user.getRegistriertAm() != null ? user.getRegistriertAm().toString() : null);
        daten.put("profilbildId", user.getProfilbildId() == null ? null : user.getProfilbildId().toString());
        daten.put("sprache", user.getSprache());
        daten.put("telefon", user.getTelefon());
        daten.put("bio", user.getBio());
        daten.put("ort", user.getOrt());
        daten.put("website", user.getWebsiteUrl());
        daten.put("positionTitel", user.getPositionTitel());
        return daten;
    }

    private List<Map<String, String>> mitgliedschaftDaten(
            List<ch.sponsorplatz.organisation.Mitgliedschaft> mitgliedschaften) {
        return mitgliedschaften.stream()
                .map(m -> Map.of(
                        "organisation", m.getOrg().getName(),
                        "rolle", m.getRolle().name()))
                .toList();
    }

    private List<Map<String, String>> watchlistDaten(UUID userId) {
        return watchlistRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(w -> Map.of(
                        "projekt", w.getProjekt().getName(),
                        "gemerkAm", w.getCreatedAt().toString()))
                .toList();
    }
}
