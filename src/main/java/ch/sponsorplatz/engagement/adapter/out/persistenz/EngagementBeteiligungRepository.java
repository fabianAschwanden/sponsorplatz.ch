package ch.sponsorplatz.engagement.adapter.out.persistenz;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EngagementBeteiligungRepository extends JpaRepository<EngagementBeteiligungEntity, UUID> {

    @Query("""
            select distinct b from EngagementBeteiligungEntity b
              join fetch b.sponsor
              left join fetch b.gegenleistungen
             where b.engagement.id = :engagementId and b.sponsor.id = :sponsorId
            """)
    Optional<EngagementBeteiligungEntity> findeNachEngagementUndSponsor(
            @Param("engagementId") UUID engagementId, @Param("sponsorId") UUID sponsorId);

    @Query("select b.engagement.id from EngagementBeteiligungEntity b where b.id = :id")
    Optional<UUID> findeEngagementId(@Param("id") UUID beteiligungId);

    @Query("""
            select distinct b from EngagementBeteiligungEntity b
              join fetch b.sponsor
              left join fetch b.gegenleistungen
             where b.engagement.id = :engagementId
             order by b.eingeladenAm, b.id
            """)
    List<EngagementBeteiligungEntity> findeAnsichtenNachEngagement(
            @Param("engagementId") UUID engagementId);

    boolean existsByEngagement_IdAndSponsor_Id(UUID engagementId, UUID sponsorId);
}
