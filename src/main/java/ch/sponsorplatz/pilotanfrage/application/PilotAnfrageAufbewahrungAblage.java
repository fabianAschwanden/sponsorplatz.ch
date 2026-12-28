package ch.sponsorplatz.pilotanfrage.application;

import java.time.Instant;

public interface PilotAnfrageAufbewahrungAblage {

    int loescheAbgeschlosseneVor(Instant stichtag, int stapelgroesse);
}
