package ch.sponsorplatz.gegenleistung.adapter.out.persistenz;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Collection;
import java.util.UUID;

public interface GegenleistungRepository extends JpaRepository<GegenleistungEntity, UUID> {

    @Query("""
            select g from GegenleistungEntity g
              join fetch g.typ
             where g.paketId = :paketId
             order by g.position
            """)
    List<GegenleistungEntity> findeNachPaket(@Param("paketId") UUID paketId);

    @Query("""
            select g from GegenleistungEntity g
              join fetch g.typ
             where g.paketId in :paketIds
               and g.typ.aktiv = true
             order by g.paketId, g.position
            """)
    List<GegenleistungEntity> findeAktiveNachPaketen(@Param("paketIds") Collection<UUID> paketIds);

    @Query("""
            select distinct g.paketId from GegenleistungEntity g
             where g.paketId in :paketIds
               and g.typ.aktiv = true
            """)
    List<UUID> findeAktivierbarePaketIds(@Param("paketIds") Collection<UUID> paketIds);

    @Modifying
    @Query("delete from GegenleistungEntity g where g.paketId = :paketId")
    void loescheNachPaket(@Param("paketId") UUID paketId);
}
