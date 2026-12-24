package ch.sponsorplatz.lead.adapter.out.persistenz;

import ch.sponsorplatz.lead.domain.LeadStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeadRepository extends JpaRepository<LeadEntity, UUID> {

    List<LeadEntity> findByBesitzendeOrganisationIdOrderByErstelltAmDesc(UUID organisationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select lead from LeadEntity lead where lead.widerrufsTokenHash = :tokenHash")
    Optional<LeadEntity> findeUndSperreNachWiderrufsTokenHash(@Param("tokenHash") String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select lead from LeadEntity lead
            where lead.besitzendeOrganisationId = :organisationId and lead.id = :leadId
            """)
    Optional<LeadEntity> findeUndSperreStatus(
            @Param("organisationId") UUID organisationId, @Param("leadId") UUID leadId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select lead from LeadEntity lead
            where lead.status = :status and lead.erstelltAm < :stichtag
            order by lead.erstelltAm
            """)
    List<LeadEntity> findeUndSperreNeueKontakteVor(
            @Param("status") LeadStatus status, @Param("stichtag") Instant stichtag);
}
