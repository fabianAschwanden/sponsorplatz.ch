package ch.sponsorplatz.pilotanfrage.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Period;
import java.time.ZoneOffset;

@Service
public class PilotAnfrageAufbewahrungService {

    private static final int STAPELGROESSE = 500;

    private final PilotAnfrageAufbewahrungAblage ablage;
    private final Clock clock;
    private final PilotAnfrageAufbewahrungsfrist frist;

    public PilotAnfrageAufbewahrungService(
            PilotAnfrageAufbewahrungAblage ablage,
            Clock clock,
            PilotAnfrageAufbewahrungsfrist frist) {
        this.ablage = ablage;
        this.clock = clock;
        this.frist = frist;
    }

    @Transactional
    public int bereinigeAbgeschlosseneAnfragen() {
        if (frist.periode().isZero() || frist.periode().isNegative()) {
            throw new IllegalArgumentException("Die Aufbewahrungsfrist muss positiv sein.");
        }
        var stichtag = clock.instant().atZone(ZoneOffset.UTC).minus(frist.periode()).toInstant();
        int gesamt = 0;
        int geloescht;
        do {
            geloescht = ablage.loescheAbgeschlosseneVor(stichtag, STAPELGROESSE);
            gesamt += geloescht;
        } while (geloescht == STAPELGROESSE);
        return gesamt;
    }
}
