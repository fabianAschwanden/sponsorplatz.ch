package ch.sponsorplatz.pilotanfrage.application;

public interface PilotEinladungTokenPort {

    PilotEinladungToken erzeuge();

    String hashe(String token);
}
