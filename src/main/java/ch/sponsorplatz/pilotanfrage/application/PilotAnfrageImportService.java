package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class PilotAnfrageImportService {

    private static final Logger log = LoggerFactory.getLogger(PilotAnfrageImportService.class);
    private final PilotAnfrageImportAblage ablage;
    private final PilotAnfrageAdminRechtePort rechte;
    private final PilotAnfrageImportProtokollPort protokoll;

    public PilotAnfrageImportService(
            PilotAnfrageImportAblage ablage,
            PilotAnfrageAdminRechtePort rechte,
            PilotAnfrageImportProtokollPort protokoll) {
        this.ablage = ablage;
        this.rechte = rechte;
        this.protokoll = protokoll;
    }

    @Transactional(readOnly = true)
    public PilotAnfrageImportVorschau pruefe(UUID benutzerId, PilotAnfrageImportDatei datei) {
        pruefeAdmin(benutzerId);
        List<PilotAnfrageImportDatensatz> datensaetze = datei.datensaetze();
        Set<String> bereitsVorhandeneQuellIds = ablage.findeDoppelteQuellIds(datensaetze);
        Set<String> geseheneQuellIds = new HashSet<>();
        Set<Identitaet> geseheneIdentitaeten = new HashSet<>();
        int neu = 0;
        int bereitsVorhanden = 0;
        int quellstatusAbweichend = 0;
        int ohnePlz = 0;

        for (PilotAnfrageImportDatensatz datensatz : datensaetze) {
            boolean quellIdBereitsGesehen = !geseheneQuellIds.add(datensatz.quellId());
            boolean identitaetBereitsGesehen = !geseheneIdentitaeten.add(Identitaet.von(datensatz.anfrage()));
            boolean doppelt = bereitsVorhandeneQuellIds.contains(datensatz.quellId())
                    || quellIdBereitsGesehen
                    || identitaetBereitsGesehen;
            if (doppelt) {
                bereitsVorhanden++;
            } else {
                neu++;
                if (datensatz.anfrage().plz().isBlank()) {
                    ohnePlz++;
                }
                if (datensatz.quellstatusAbweichend()) {
                    quellstatusAbweichend++;
                }
            }
        }

        return new PilotAnfrageImportVorschau(
                UUID.randomUUID(), neu, bereitsVorhanden, quellstatusAbweichend, ohnePlz, datei.fehlerzeilen());
    }

    @Transactional
    public PilotAnfrageImportErgebnis uebernehme(
            UUID benutzerId, PilotAnfrageImportDatei datei, boolean fehlerzeilenAuslassen) {
        pruefeAdmin(benutzerId);
        if (!datei.fehlerzeilen().isEmpty() && !fehlerzeilenAuslassen) {
            throw new PilotAnfrageImportFehlerzeilenException();
        }

        List<PilotAnfrageImportDatensatz> datensaetze = datei.datensaetze();
        Set<String> bereitsVorhandeneQuellIds = ablage.findeDoppelteQuellIds(datensaetze);
        Set<String> geseheneQuellIds = new HashSet<>();
        Set<Identitaet> geseheneIdentitaeten = new HashSet<>();
        List<PilotAnfrageImportDatensatz> neueDatensaetze = new ArrayList<>();
        int bereitsVorhanden = 0;
        int quellstatusGeaendert = 0;

        for (PilotAnfrageImportDatensatz datensatz : datensaetze) {
            boolean quellIdBereitsGesehen = !geseheneQuellIds.add(datensatz.quellId());
            boolean identitaetBereitsGesehen = !geseheneIdentitaeten.add(Identitaet.von(datensatz.anfrage()));
            boolean doppelt = bereitsVorhandeneQuellIds.contains(datensatz.quellId())
                    || quellIdBereitsGesehen
                    || identitaetBereitsGesehen;
            if (doppelt) {
                bereitsVorhanden++;
                continue;
            }
            neueDatensaetze.add(datensatz);
            if (datensatz.quellstatusAbweichend()) {
                quellstatusGeaendert++;
            }
        }

        ablage.speichereAlle(neueDatensaetze);
        List<String> quellIds = neueDatensaetze.stream()
                .map(PilotAnfrageImportDatensatz::quellId)
                .toList();
        int fehlerAusgelassen = fehlerzeilenAuslassen ? datei.fehlerzeilen().size() : 0;
        protokoll.protokolliere(
                benutzerId,
                neueDatensaetze.size(),
                bereitsVorhanden,
                fehlerAusgelassen,
                quellstatusGeaendert,
                quellIds);
        log.info(
                "HOSTPOINT-Import: neu={} doppelt={} fehlerAusgelassen={} statusGeaendert={} quellIds={}",
                neueDatensaetze.size(), bereitsVorhanden, fehlerAusgelassen, quellstatusGeaendert, quellIds);
        return new PilotAnfrageImportErgebnis(
                neueDatensaetze.size(), bereitsVorhanden, fehlerAusgelassen, quellstatusGeaendert);
    }

    private void pruefeAdmin(UUID benutzerId) {
        if (benutzerId == null || !rechte.istPlattformAdmin(benutzerId)) {
            throw new PilotAnfrageZugriffVerweigertException();
        }
    }

    private record Identitaet(String email, String organisationsName, String rolle) {
        static Identitaet von(PilotAnfrage anfrage) {
            return new Identitaet(
                    normalisiere(anfrage.email()),
                    normalisiere(anfrage.organisationsName()),
                    anfrage.rolle().name());
        }

        private static String normalisiere(String wert) {
            return wert == null ? "" : wert.strip().toLowerCase(Locale.ROOT);
        }
    }
}
