package ch.sponsorplatz.audit;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

    List<AuditLog> findTop100ByOrderByZeitpunktDesc();

    List<AuditLog> findByBereichOrderByZeitpunktDesc(String bereich);

    List<AuditLog> findByBenutzerIdOrderByZeitpunktDesc(UUID benutzerId);

    List<AuditLog> findByZeitpunktBetweenOrderByZeitpunktDesc(Instant von, Instant bis);

    List<AuditLog> findByZeitpunktBeforeOrderByZeitpunktAsc(Instant stichtag, Pageable pageable);

    long countByBereich(String bereich);

    List<AuditLog> findByZielIdOrderByZeitpunktDesc(UUID zielId);

    @Query("""
            select a from AuditLog a
             where a.benutzerId = :userId
                or a.zielId = :userId
                or lower(coalesce(a.benutzerEmail, '')) = lower(:email)
                or lower(coalesce(a.details, '')) like lower(concat('%', :email, '%'))
                or lower(coalesce(a.details, '')) like lower(concat('%', :anzeigename, '%'))
            """)
    List<AuditLog> findeFuerKontopseudonymisierung(
            @Param("userId") UUID userId,
            @Param("email") String email,
            @Param("anzeigename") String anzeigename);

    @Query("""
            select a from AuditLog a
             where a.zielId = :organisationId
                or lower(coalesce(a.details, '')) like lower(concat('%', :organisationsName, '%'))
            """)
    List<AuditLog> findeFuerOrganisationspseudonymisierung(
            @Param("organisationId") UUID organisationId,
            @Param("organisationsName") String organisationsName);
}

