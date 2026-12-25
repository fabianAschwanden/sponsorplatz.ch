package ch.sponsorplatz.engagement.application;

import java.util.List;

public record AgenturMarkeMarktgebiet(
        String name, List<AgenturMarkeAgentur> agenturen, AgenturMarkeKennzahlen summe) {

    public AgenturMarkeMarktgebiet {
        agenturen = List.copyOf(agenturen);
    }
}
