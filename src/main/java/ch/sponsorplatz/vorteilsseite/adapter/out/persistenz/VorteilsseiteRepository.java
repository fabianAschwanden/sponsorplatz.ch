package ch.sponsorplatz.vorteilsseite.adapter.out.persistenz;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface VorteilsseiteRepository extends JpaRepository<VorteilsseiteEntity, UUID> {

    Optional<VorteilsseiteEntity> findByKurzlink(String kurzlink);

    List<VorteilsseiteEntity> findByVereinIdOrPartnerIdOrderByKurzlink(UUID vereinId, UUID partnerId);

    boolean existsByVereinId(UUID vereinId);
}
