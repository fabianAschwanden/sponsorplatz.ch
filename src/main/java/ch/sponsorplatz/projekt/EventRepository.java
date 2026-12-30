package ch.sponsorplatz.projekt;

import ch.sponsorplatz.organisation.OrgStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EventRepository extends JpaRepository<Event, UUID> {

    @EntityGraph(attributePaths = "org")
    Optional<Event> findBySlug(String slug);

    boolean existsByKurzlink(String kurzlink);

    @Query("""
            select e from Event e join fetch e.org o
             where e.kurzlink = :kurzlink and e.oeffentlich = true
               and o.status in :status
            """)
    Optional<Event> findeOeffentlichenAnlass(
            @Param("kurzlink") String kurzlink, @Param("status") Collection<OrgStatus> status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select e from Event e join fetch e.org
             where e.id = :eventId and e.org.id = :orgId
            """)
    Optional<Event> findeUndSperreNachOrg(
            @Param("eventId") UUID eventId, @Param("orgId") UUID orgId);

    Optional<Event> findByIdAndOrgId(UUID id, UUID orgId);

    List<Event> findByOrgIdOrderByDatumAsc(UUID orgId);

    Optional<Event> findFirstByOrgIdAndDatumGreaterThanEqualOrderByDatumAsc(UUID orgId, LocalDate ab);

    List<Event> findByOrgIdInAndDatumGreaterThanEqualOrderByDatumAsc(
            Collection<UUID> orgIds, LocalDate ab);

    long countByOrgId(UUID orgId);
}

