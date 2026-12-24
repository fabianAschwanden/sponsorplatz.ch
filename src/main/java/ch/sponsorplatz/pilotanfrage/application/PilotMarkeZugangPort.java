package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;

public interface PilotMarkeZugangPort {

    boolean hatZugang(PilotAnfrage anfrage);
}
