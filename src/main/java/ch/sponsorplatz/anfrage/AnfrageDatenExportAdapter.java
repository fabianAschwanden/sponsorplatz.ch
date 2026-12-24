package ch.sponsorplatz.anfrage;

import ch.sponsorplatz.benutzer.application.DatenExportBeitrag;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Component
public class AnfrageDatenExportAdapter implements DatenExportBeitrag {

    private final SponsoringAnfrageRepository anfragen;
    private final NachrichtRepository nachrichten;

    public AnfrageDatenExportAdapter(
            SponsoringAnfrageRepository anfragen, NachrichtRepository nachrichten) {
        this.anfragen = anfragen;
        this.nachrichten = nachrichten;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> exportiere(UUID userId, String email, List<UUID> organisationsIds) {
        Set<UUID> anfrageIds = new HashSet<>();
        if (!organisationsIds.isEmpty()) {
            anfragen.findByAnfragenderOrgIdInOrderByCreatedAtDesc(organisationsIds)
                    .forEach(anfrage -> anfrageIds.add(anfrage.getId()));
            anfragen.findByEmpfaengerOrgIdInOrderByCreatedAtDesc(organisationsIds)
                    .forEach(anfrage -> anfrageIds.add(anfrage.getId()));
        }
        anfragen.findByErstelltVonIdOrderByCreatedAtDesc(userId)
                .forEach(anfrage -> anfrageIds.add(anfrage.getId()));
        List<SponsoringAnfrage> alleAnfragen = anfrageIds.isEmpty()
                ? List.of()
                : anfragen.findAllById(anfrageIds).stream()
                        .sorted(Comparator.comparing(SponsoringAnfrage::getCreatedAt).reversed())
                        .toList();
        List<Map<String, Object>> anfrageDaten = alleAnfragen.stream()
                .map(this::anfrageDaten).toList();
        List<UUID> ids = alleAnfragen.stream().map(SponsoringAnfrage::getId).toList();
        List<Map<String, Object>> nachrichtenDaten = ids.isEmpty()
                ? List.of()
                : nachrichten.findByAnfrageIdInOrderByCreatedAtAsc(ids).stream()
                        .map(this::nachrichtDaten).toList();
        return Map.of("anfragen", anfrageDaten, "nachrichten", nachrichtenDaten);
    }

    private Map<String, Object> anfrageDaten(SponsoringAnfrage anfrage) {
        Map<String, Object> daten = new LinkedHashMap<>();
        daten.put("id", anfrage.getId().toString());
        daten.put("betreff", anfrage.getBetreff());
        daten.put("paket", anfrage.getPaket() == null ? null : anfrage.getPaket().getName());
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
        daten.put("wunschbetragChf", anfrage.getWunschBetragChf());
        return daten;
    }

    private Map<String, Object> nachrichtDaten(Nachricht nachricht) {
        Map<String, Object> daten = new LinkedHashMap<>();
        daten.put("anfrageId", nachricht.getAnfrage().getId().toString());
        daten.put("absender", nachricht.getAbsender().getAnzeigename());
        daten.put("text", nachricht.getText());
        daten.put("gesendetAm", nachricht.getCreatedAt().toString());
        return daten;
    }
}
