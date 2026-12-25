package ch.sponsorplatz.vorteilsseite.adapter.out.persistenz;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PartnerbetriebRepository extends JpaRepository<PartnerbetriebEntity, UUID> {

    List<PartnerbetriebEntity> findByVorteilsseiteId(UUID vorteilsseiteId);
}
