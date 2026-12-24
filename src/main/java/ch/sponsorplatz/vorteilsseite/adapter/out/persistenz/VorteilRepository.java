package ch.sponsorplatz.vorteilsseite.adapter.out.persistenz;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface VorteilRepository extends JpaRepository<VorteilEntity, UUID> {

    List<VorteilEntity> findByVorteilsseiteIdOrderByPositionAsc(UUID vorteilsseiteId);

    void deleteByVorteilsseiteId(UUID vorteilsseiteId);
}
