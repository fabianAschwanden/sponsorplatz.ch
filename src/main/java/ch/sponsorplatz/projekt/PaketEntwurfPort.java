package ch.sponsorplatz.projekt;

import java.util.List;
import java.util.UUID;

public interface PaketEntwurfPort {

    List<PaketEntwurfView> findeBereiteFuerOrganisationen(List<UUID> organisationIds, String email);

    PaketEntwurfView findeBereitenFuerBearbeitung(UUID organisationId, UUID entwurfId, String email);

    void markiereUebernommen(UUID organisationId, UUID entwurfId, String email);

    void verwerfe(UUID organisationId, UUID entwurfId, String email);
}
