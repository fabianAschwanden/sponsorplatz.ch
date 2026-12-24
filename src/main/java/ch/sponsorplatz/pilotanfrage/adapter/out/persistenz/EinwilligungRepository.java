package ch.sponsorplatz.pilotanfrage.adapter.out.persistenz;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.UUID;
import java.util.List;

@Repository
public interface EinwilligungRepository extends JpaRepository<EinwilligungEntity, UUID> {

    @Query(value = """
            select e.* from einwilligung e
              join pilot_anfrage a on a.id = e.bezug_id
             where e.bezug_art = 'PILOT_ANFRAGE'
               and lower(a.email) = lower(:email)
             order by e.zeitpunkt
            """, nativeQuery = true)
    List<EinwilligungEntity> findeFuerPerson(@Param("email") String email);
}
