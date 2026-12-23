package ch.sponsorplatz.pilotanfrage.application;

import java.util.UUID;

public interface PilotAnfrageAdminRechtePort {

    boolean istPlattformAdmin(UUID benutzerId);
}
