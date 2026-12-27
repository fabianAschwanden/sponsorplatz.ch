package ch.sponsorplatz.pilotanfrage.application;

import java.util.Optional;

public interface PilotVereinsDublettenPort {

    Optional<String> findeBestehendenVereinsnamen(String name, String plz);
}
