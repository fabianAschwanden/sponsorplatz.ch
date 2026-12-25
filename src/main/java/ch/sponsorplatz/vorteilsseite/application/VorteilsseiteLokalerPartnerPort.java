package ch.sponsorplatz.vorteilsseite.application;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VorteilsseiteLokalerPartnerPort {

    List<PartnerView> findeGeprueftePartner();

    Optional<PartnerView> findeGeprueftenPartner(UUID organisationId);

    record PartnerView(UUID id, String slug, String name) {
    }
}
