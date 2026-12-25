package ch.sponsorplatz.engagement.application;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record EngagementSchaufensterDatensatz(
        UUID id,
        String vereinName,
        String vereinSlug,
        String vereinPostleitzahl,
        boolean vereinBeispiel,
        List<EngagementSchaufensterSponsor> sponsoren,
        String bringtVerein,
        String bringtSponsor,
        String bringtMitglieder,
        LocalDate laufzeitVon,
        LocalDate laufzeitBis) {

    public EngagementSchaufensterDatensatz {
        sponsoren = List.copyOf(sponsoren);
    }
}
