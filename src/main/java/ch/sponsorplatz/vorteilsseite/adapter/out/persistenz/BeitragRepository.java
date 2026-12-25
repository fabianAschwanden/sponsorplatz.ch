package ch.sponsorplatz.vorteilsseite.adapter.out.persistenz;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface BeitragRepository extends JpaRepository<BeitragEntity, UUID> {

    List<BeitragEntity> findByVorteilsseiteIdOrderByDatumDescErstelltAmDesc(UUID vorteilsseiteId);

}
