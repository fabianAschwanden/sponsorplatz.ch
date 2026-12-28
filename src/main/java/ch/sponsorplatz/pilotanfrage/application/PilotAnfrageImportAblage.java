package ch.sponsorplatz.pilotanfrage.application;

import java.util.List;
import java.util.Set;

public interface PilotAnfrageImportAblage {

    Set<String> findeDoppelteQuellIds(List<PilotAnfrageImportDatensatz> datensaetze);

    void speichereAlle(List<PilotAnfrageImportDatensatz> datensaetze);
}
