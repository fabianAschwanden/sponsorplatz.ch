package ch.sponsorplatz.engagement.application;

import java.util.List;

public record MarkeCockpitAnsicht(
        String slug,
        String name,
        List<AgenturMarkeAgentur> agenturen,
        List<AgenturMarkeMarktgebiet> marktgebiete,
        AgenturMarkeKennzahlen summe,
        boolean kontakteAktiv) {

    public MarkeCockpitAnsicht {
        agenturen = List.copyOf(agenturen);
        marktgebiete = List.copyOf(marktgebiete);
    }
}
