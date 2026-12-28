package ch.sponsorplatz.pilotanfrage.adapter.out.persistenz;

import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;

@Repository
public interface PilotAnfrageRepository extends JpaRepository<PilotAnfrageEntity, UUID> {

    Optional<PilotAnfrageEntity> findFirstByEmailIgnoreCaseAndOrganisationsNameIgnoreCaseAndRolleAndAktualisiertAmAfterOrderByAktualisiertAmDesc(
            String email, String organisationsName, PilotAnfrageRolle rolle, Instant seit);

    List<PilotAnfrageEntity> findAllByOrderByEingereichtAmAsc();

    List<PilotAnfrageEntity> findByStatusOrderByEingereichtAmAsc(String status);

    List<PilotAnfrageEntity> findByHerkunftAndHerkunftIdIn(String herkunft, Set<String> herkunftIds);

    @Query("""
            select a from PilotAnfrageEntity a
             where lower(a.email) in :emails
               and lower(a.organisationsName) in :organisationsNamen
               and a.rolle in :rollen
            """)
    List<PilotAnfrageEntity> findeMoeglicheDubletten(
            @Param("emails") Set<String> emails,
            @Param("organisationsNamen") Set<String> organisationsNamen,
            @Param("rollen") Set<ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle> rollen);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from PilotAnfrageEntity a where a.id = :id")
    Optional<PilotAnfrageEntity> findeNachIdFuerUpdate(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select a from PilotAnfrageEntity a
             where a.status in ('ZUGESAGT', 'ABGELEHNT')
               and a.aktualisiertAm < :stichtag
             order by a.aktualisiertAm
            """)
    List<PilotAnfrageEntity> findeAbgelaufeneAbgeschlossene(
            @Param("stichtag") Instant stichtag, Pageable pageable);
}
