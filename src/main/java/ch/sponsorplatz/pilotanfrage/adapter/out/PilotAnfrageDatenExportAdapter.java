package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.benutzer.application.DatenExportBeitrag;
import ch.sponsorplatz.pilotanfrage.adapter.out.persistenz.EinwilligungEntity;
import ch.sponsorplatz.pilotanfrage.adapter.out.persistenz.EinwilligungRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class PilotAnfrageDatenExportAdapter implements DatenExportBeitrag {

    private final EinwilligungRepository einwilligungen;

    public PilotAnfrageDatenExportAdapter(EinwilligungRepository einwilligungen) {
        this.einwilligungen = einwilligungen;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> exportiere(UUID userId, String email, List<UUID> organisationsIds) {
        List<Map<String, Object>> daten = email == null ? List.of()
                : einwilligungen.findeFuerPerson(email).stream().map(this::einwilligungDaten).toList();
        return Map.of("einwilligungen", daten);
    }

    private Map<String, Object> einwilligungDaten(EinwilligungEntity einwilligung) {
        Map<String, Object> daten = new LinkedHashMap<>();
        daten.put("zweck", einwilligung.getZweck());
        daten.put("wortlaut", einwilligung.getWortlaut());
        daten.put("zeitpunkt", einwilligung.getZeitpunkt().toString());
        return daten;
    }
}
