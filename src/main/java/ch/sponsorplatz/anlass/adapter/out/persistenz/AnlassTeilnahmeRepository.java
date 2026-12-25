package ch.sponsorplatz.anlass.adapter.out.persistenz;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AnlassTeilnahmeRepository extends JpaRepository<AnlassTeilnahmeEntity, AnlassTeilnahmeId> {

    @Query("select count(t) from AnlassTeilnahmeEntity t where t.id.eventId = :eventId")
    long countByEventId(@Param("eventId") UUID eventId);

    @Query("select count(t) > 0 from AnlassTeilnahmeEntity t "
            + "where t.id.eventId = :eventId and t.id.losnummer = :losnummer")
    boolean existiert(@Param("eventId") UUID eventId, @Param("losnummer") String losnummer);

    @Query("select t.id.losnummer from AnlassTeilnahmeEntity t "
            + "where t.id.eventId = :eventId order by t.id.losnummer")
    List<String> findeLosnummern(@Param("eventId") UUID eventId);
}
