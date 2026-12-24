package ch.sponsorplatz.engagement.adapter.out.persistenz;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EngagementRepository extends JpaRepository<EngagementEntity, UUID> {

    @Query("select e.id from EngagementEntity e where e.anfrageId = :anfrageId")
    Optional<UUID> findeIdNachAnfrage(@Param("anfrageId") UUID anfrageId);

    @Query("""
            select distinct e from EngagementEntity e
              join fetch e.verein
              join fetch e.sponsor
              join fetch e.paket p
              join fetch p.projekt
              left join fetch e.gegenleistungen
             where e.veroeffentlicht = true
                and e.verein.status in (
                    ch.sponsorplatz.organisation.OrgStatus.VERIFIED,
                    ch.sponsorplatz.organisation.OrgStatus.ACTIVE)
                and e.sponsor.status in (
                    ch.sponsorplatz.organisation.OrgStatus.VERIFIED,
                    ch.sponsorplatz.organisation.OrgStatus.ACTIVE)
             order by e.erstelltAm desc
            """)
    List<EngagementEntity> findeVeroeffentlichte();

    @Query("""
            select distinct e from EngagementEntity e
              join fetch e.verein
              join fetch e.sponsor
              join fetch e.paket p
              join fetch p.projekt
              left join fetch e.gegenleistungen
             where e.veroeffentlicht = true and e.sponsor.id = :sponsorId
                and e.verein.status in (
                    ch.sponsorplatz.organisation.OrgStatus.VERIFIED,
                    ch.sponsorplatz.organisation.OrgStatus.ACTIVE)
                and e.sponsor.status in (
                    ch.sponsorplatz.organisation.OrgStatus.VERIFIED,
                    ch.sponsorplatz.organisation.OrgStatus.ACTIVE)
             order by e.erstelltAm desc
            """)
    List<EngagementEntity> findeVeroeffentlichteNachSponsor(@Param("sponsorId") UUID sponsorId);

    @Query("""
            select distinct e from EngagementEntity e
              join fetch e.verein
              join fetch e.sponsor
              join fetch e.paket p
              join fetch p.projekt
              left join fetch e.gegenleistungen
             where e.verein.id = :organisationId or e.sponsor.id = :organisationId
             order by e.erstelltAm desc
            """)
    List<EngagementEntity> findeNachOrganisation(@Param("organisationId") UUID organisationId);

    @Query("""
            select distinct e from EngagementEntity e
              join fetch e.verein
              join fetch e.sponsor
              join fetch e.paket p
              join fetch p.projekt
              left join fetch e.gegenleistungen
             where e.id = :id
            """)
    Optional<EngagementEntity> findeNachId(@Param("id") UUID id);

    @Query("select e.anfrageId, e.id from EngagementEntity e where e.anfrageId in :anfrageIds")
    List<Object[]> findeIdPaareNachAnfragen(@Param("anfrageIds") Collection<UUID> anfrageIds);
}
