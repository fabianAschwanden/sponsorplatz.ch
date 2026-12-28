package ch.sponsorplatz.pilotanfrage.adapter.out.persistenz;

import ch.sponsorplatz.pilotanfrage.domain.PilotPaketEntwurfStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PilotPaketEntwurfRepository extends JpaRepository<PilotPaketEntwurfEntity, UUID> {

    List<PilotPaketEntwurfEntity> findByOrganisationIdInAndStatusOrderByErstelltAmAsc(
            Collection<UUID> organisationIds, PilotPaketEntwurfStatus status);

    Optional<PilotPaketEntwurfEntity> findByIdAndOrganisationIdAndStatus(
            UUID id, UUID organisationId, PilotPaketEntwurfStatus status);

    @Modifying
    @Query("delete from PilotPaketEntwurfEntity e where e.pilotAnfrageId in :anfrageIds")
    int loescheFuerPilotAnfragen(@Param("anfrageIds") Collection<UUID> anfrageIds);
}
