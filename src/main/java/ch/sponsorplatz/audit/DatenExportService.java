package ch.sponsorplatz.audit;

import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import ch.sponsorplatz.projekt.WatchlistRepository;
import ch.sponsorplatz.anfrage.Nachricht;
import ch.sponsorplatz.anfrage.NachrichtRepository;
import ch.sponsorplatz.anfrage.SponsoringAnfrage;
import ch.sponsorplatz.anfrage.SponsoringAnfrageRepository;
import ch.sponsorplatz.pilotanfrage.adapter.out.persistenz.EinwilligungEntity;
import ch.sponsorplatz.pilotanfrage.adapter.out.persistenz.EinwilligungRepository;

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
    private final SponsoringAnfrageRepository anfrageRepository;
    private final NachrichtRepository nachrichtRepository;
    private final EinwilligungRepository einwilligungRepository;

    public DatenExportService(AppUserRepository appUserRepository,
            MitgliedschaftRepository mitgliedschaftRepository,
            WatchlistRepository watchlistRepository,
            SponsoringAnfrageRepository anfrageRepository,
            NachrichtRepository nachrichtRepository,
            EinwilligungRepository einwilligungRepository) {
        this.appUserRepository = appUserRepository;
        this.mitgliedschaftRepository = mitgliedschaftRepository;
        this.watchlistRepository = watchlistRepository;
        this.anfrageRepository = anfrageRepository;
        this.nachrichtRepository = nachrichtRepository;
        this.einwilligungRepository = einwilligungRepository;
    }

    public Map<String, Object> exportiere(UUID userId) {
        Map<String, Object> export = new LinkedHashMap<>();
        AppUser user = appUserRepository.findById(userId).orElse(null);
        export.put("benutzer", user == null ? Map.of() : benutzerDaten(user));
        List<ch.sponsorplatz.organisation.Mitgliedschaft> mitgliedschaften =
                mitgliedschaftRepository.findByUserId(userId);
        export.put("mitgliedschaften", mitgliedschaftDaten(mitgliedschaften));
        export.put("projekt/watchlist", watchlistDaten(userId));
        List<SponsoringAnfrage> anfragen = anfragenDaten(userId, mitgliedschaften);
        export.put("anfragen", anfragen.stream().map(this::anfrageDaten).toList());
        export.put("nachrichten", nachrichtenDaten(anfragen));
        export.put("einwilligungen", user == null ? List.of() : einwilligungenDaten(user.getEmail()));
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

    private List<SponsoringAnfrage> anfragenDaten(
            UUID userId, List<ch.sponsorplatz.organisation.Mitgliedschaft> mitgliedschaften) {
        Set<UUID> ids = new HashSet<>();
        List<UUID> organisationsIds = mitgliedschaften.stream()
                .map(m -> m.getOrg().getId()).distinct().toList();
        if (!organisationsIds.isEmpty()) {
            anfrageRepository.findByAnfragenderOrgIdInOrderByCreatedAtDesc(organisationsIds)
                    .forEach(a -> ids.add(a.getId()));
            anfrageRepository.findByEmpfaengerOrgIdInOrderByCreatedAtDesc(organisationsIds)
                    .forEach(a -> ids.add(a.getId()));
        }
        anfrageRepository.findByErstelltVonIdOrderByCreatedAtDesc(userId)
                .forEach(a -> ids.add(a.getId()));
        if (ids.isEmpty()) {
            return List.of();
        }
        return anfrageRepository.findAllById(ids).stream()
                .sorted(Comparator.comparing(SponsoringAnfrage::getCreatedAt).reversed())
                .toList();
    }

    private Map<String, Object> anfrageDaten(SponsoringAnfrage anfrage) {
        Map<String, Object> daten = new LinkedHashMap<>();
        daten.put("id", anfrage.getId().toString());
        daten.put("betreff", anfrage.getBetreff());
        daten.put("anfragendeOrganisation", anfrage.getAnfragenderOrg().getName());
        daten.put("empfangendeOrganisation", anfrage.getEmpfaengerOrg().getName());
        daten.put("status", anfrage.getStatus().name());
        daten.put("nachricht", anfrage.getNachricht());
        daten.put("antwort", anfrage.getAntwort());
        daten.put("kontaktName", anfrage.getKontaktName());
        daten.put("kontaktEmail", anfrage.getKontaktEmail());
        daten.put("erstelltAm", anfrage.getCreatedAt().toString());
        daten.put("beantwortetAm", anfrage.getBeantwortetAm() == null
                ? null : anfrage.getBeantwortetAm().toString());
        return daten;
    }

    private List<Map<String, Object>> nachrichtenDaten(List<SponsoringAnfrage> anfragen) {
        if (anfragen.isEmpty()) {
            return List.of();
        }
        Collection<UUID> anfrageIds = anfragen.stream().map(SponsoringAnfrage::getId).toList();
        List<Map<String, Object>> daten = new ArrayList<>();
        for (Nachricht nachricht : nachrichtRepository.findByAnfrageIdInOrderByCreatedAtAsc(anfrageIds)) {
            Map<String, Object> eintrag = new LinkedHashMap<>();
            eintrag.put("anfrageId", nachricht.getAnfrage().getId().toString());
            eintrag.put("absender", nachricht.getAbsender().getAnzeigename());
            eintrag.put("text", nachricht.getText());
            eintrag.put("gesendetAm", nachricht.getCreatedAt().toString());
            daten.add(eintrag);
        }
        return List.copyOf(daten);
    }

    private List<Map<String, Object>> einwilligungenDaten(String email) {
        return einwilligungRepository.findeFuerPerson(email).stream()
                .map(this::einwilligungDaten)
                .toList();
    }

    private Map<String, Object> einwilligungDaten(EinwilligungEntity einwilligung) {
        Map<String, Object> daten = new LinkedHashMap<>();
        daten.put("zweck", einwilligung.getZweck());
        daten.put("wortlaut", einwilligung.getWortlaut());
        daten.put("zeitpunkt", einwilligung.getZeitpunkt().toString());
        return daten;
    }

    private List<Map<String, String>> watchlistDaten(UUID userId) {
        return watchlistRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(w -> Map.of(
                        "projekt", w.getProjekt().getName(),
                        "gemerkAm", w.getCreatedAt().toString()))
                .toList();
    }
}
