package ch.sponsorplatz.pilotanfrage.application;

import java.util.Optional;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;

public interface PilotOrganisationDublettenPort {

    Optional<String> findeBestehendenOrganisationsnamen(String name, String plz, PilotAnfrageRolle rolle);
}
