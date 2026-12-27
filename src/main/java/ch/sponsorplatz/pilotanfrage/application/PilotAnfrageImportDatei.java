package ch.sponsorplatz.pilotanfrage.application;

import java.util.List;

public record PilotAnfrageImportDatei(
        List<PilotAnfrageImportDatensatz> datensaetze,
        List<PilotAnfrageImportFehler> fehlerzeilen) {

    public PilotAnfrageImportDatei {
        datensaetze = List.copyOf(datensaetze);
        fehlerzeilen = List.copyOf(fehlerzeilen);
    }
}
