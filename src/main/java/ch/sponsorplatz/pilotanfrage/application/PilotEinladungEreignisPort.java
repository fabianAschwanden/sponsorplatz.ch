package ch.sponsorplatz.pilotanfrage.application;

public interface PilotEinladungEreignisPort {

    void publiziere(PilotEinladungMailEvent ereignis);
}
