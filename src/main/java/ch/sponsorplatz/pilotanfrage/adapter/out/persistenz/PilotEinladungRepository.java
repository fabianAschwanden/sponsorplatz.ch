package ch.sponsorplatz.pilotanfrage.adapter.out.persistenz;

import ch.sponsorplatz.pilotanfrage.domain.PilotEinladungStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PilotEinladungRepository extends JpaRepository<PilotEinladungEntity, UUID> {

    long countBySponsorOrganisation_IdAndErstelltAmGreaterThanEqual(UUID sponsorOrganisationId, Instant seit);

    boolean existsBySponsorOrganisation_IdAndEmailAndStatus(
            UUID sponsorOrganisationId, String email, PilotEinladungStatus status);

    List<PilotEinladungEntity> findAllBySponsorOrganisation_IdOrderByErstelltAmDesc(UUID sponsorOrganisationId);

    @Modifying
    @Query("delete from PilotEinladungEntity e where e.pilotAnfrageId in :anfrageIds")
    int loescheFuerPilotAnfragen(@Param("anfrageIds") Collection<UUID> anfrageIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from PilotEinladungEntity e where e.tokenHash = :tokenHash")
    Optional<PilotEinladungEntity> findeNachTokenHashFuerUpdate(@Param("tokenHash") String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from PilotEinladungEntity e where e.id = :id")
    Optional<PilotEinladungEntity> findeNachIdFuerUpdate(@Param("id") UUID id);

    @Modifying
    @Query("""
            update PilotEinladungEntity e
               set e.status = ch.sponsorplatz.pilotanfrage.domain.PilotEinladungStatus.ABGELAUFEN,
                   e.email = null,
                   e.tokenHash = null
             where e.status = ch.sponsorplatz.pilotanfrage.domain.PilotEinladungStatus.OFFEN
               and e.gueltigBis <= :jetzt
            """)
    int bereinigeAbgelaufene(@Param("jetzt") Instant jetzt);
}
