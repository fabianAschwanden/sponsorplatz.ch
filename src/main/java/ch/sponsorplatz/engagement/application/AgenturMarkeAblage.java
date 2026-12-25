package ch.sponsorplatz.engagement.application;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AgenturMarkeAblage {

    Optional<OrganisationDaten> findeOrganisation(String slug);

    boolean istDirektesMitglied(String email, UUID organisationId);

    boolean istMitgliedInHierarchie(String email, UUID organisationId);

    List<AgenturDaten> findeAgenturenFuerMarke(UUID markeId);

    List<EngagementKennzahlen> findeEngagementKennzahlen(List<UUID> agenturIds);

    record OrganisationDaten(UUID id, String slug, String name, boolean agentur, boolean marke) {
    }

    record AgenturDaten(UUID id, String slug, String name, List<MarktgebietDaten> marktgebiete) {
        public AgenturDaten {
            marktgebiete = List.copyOf(marktgebiete);
        }
    }

    record MarktgebietDaten(UUID id, String name) {
    }

    record EngagementKennzahlen(UUID agenturId, long engagemente, BigDecimal betragChf) {
    }
}
