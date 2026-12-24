package ch.sponsorplatz.pilotanfrage.application;

public interface PilotEinladungMailPort {

    void sendeEinladung(PilotEinladungMailEvent ereignis);
}
