package ch.sponsorplatz.lead.adapter.out.persistenz;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeadRepository extends JpaRepository<LeadEntity, UUID> {

    List<LeadEntity> findByBesitzendeOrganisationIdOrderByErstelltAmDesc(UUID organisationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select lead from LeadEntity lead where lead.widerrufsTokenHash = :tokenHash")
    Optional<LeadEntity> findeUndSperreNachWiderrufsTokenHash(@Param("tokenHash") String tokenHash);
}
