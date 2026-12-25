package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;

import java.util.Optional;
import java.util.UUID;

public interface PilotMarkeZugangPort {

    boolean hatZugang(PilotAnfrage anfrage);

    Optional<PilotMarke> findeMarke(String name);

    Optional<PilotMarke> findeMarkeFuerUpdate(String name);

    record PilotMarke(
            UUID id, String name, boolean pilotZugang, boolean hatMitglieder, boolean hatOffeneEinladungen) {
    }
}
