package ch.sponsorplatz.pilotanfrage.application;

import java.util.List;
import java.util.UUID;

public interface PilotAnfrageImportProtokollPort {

    void protokolliere(
            UUID benutzerId,
            int uebernommen,
            int bereitsVorhanden,
            int fehlerAusgelassen,
            int quellstatusGeaendert,
            List<String> quellIds);
}
