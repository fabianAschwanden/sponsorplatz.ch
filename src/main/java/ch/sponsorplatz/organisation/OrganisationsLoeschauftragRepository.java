package ch.sponsorplatz.organisation;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrganisationsLoeschauftragRepository
        extends JpaRepository<OrganisationsLoeschauftrag, UUID> {

    boolean existsByOrganisationIdAndStatus(
            UUID organisationId, OrganisationsLoeschauftragStatus status);

    List<OrganisationsLoeschauftrag> findByStatusOrderByAngefordertAmAsc(
            OrganisationsLoeschauftragStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from OrganisationsLoeschauftrag a where a.id = :id")
    Optional<OrganisationsLoeschauftrag> findeNachIdFuerUpdate(@Param("id") UUID id);
}
