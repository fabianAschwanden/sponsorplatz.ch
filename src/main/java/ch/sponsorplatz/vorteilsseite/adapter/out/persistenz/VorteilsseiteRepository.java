package ch.sponsorplatz.vorteilsseite.adapter.out.persistenz;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface VorteilsseiteRepository extends JpaRepository<VorteilsseiteEntity, UUID> {

    Optional<VorteilsseiteEntity> findByKurzlink(String kurzlink);
}
