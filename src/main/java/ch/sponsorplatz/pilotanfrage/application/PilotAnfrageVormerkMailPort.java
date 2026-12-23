package ch.sponsorplatz.pilotanfrage.application;

import java.util.UUID;

public interface PilotAnfrageVormerkMailPort {

    void publiziere(PilotAnfrageVorgemerktEvent event);

    record PilotAnfrageVorgemerktEvent(UUID anfrageId, String email, String organisationsName) {
    }
}
