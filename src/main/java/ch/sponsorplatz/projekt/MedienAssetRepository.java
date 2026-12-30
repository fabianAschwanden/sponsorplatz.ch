package ch.sponsorplatz.projekt;

import ch.sponsorplatz.organisation.OrgStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MedienAssetRepository extends JpaRepository<MedienAsset, UUID> {

    List<MedienAsset> findByEntityTypAndEntityIdOrderBySortierungAsc(EntityTyp entityTyp, UUID entityId);

    Optional<MedienAsset> findFirstByEntityTypAndEntityIdAndAssetTypOrderBySortierungAsc(
            EntityTyp entityTyp, UUID entityId, AssetTyp assetTyp);

    @Query("""
            SELECT asset FROM MedienAsset asset
            WHERE asset.entityTyp = :entityTyp
              AND asset.entityId IN :projektIds
              AND asset.assetTyp = :assetTyp
              AND EXISTS (
                  SELECT projekt.id FROM Projekt projekt
                  WHERE projekt.id = asset.entityId
                    AND projekt.sichtbarkeit = :sichtbarkeit
                    AND projekt.org.status IN :orgStati
              )
            ORDER BY asset.sortierung ASC
            """)
    List<MedienAsset> findeOeffentlicheProjektCovers(
            @Param("projektIds") Collection<UUID> projektIds,
            @Param("entityTyp") EntityTyp entityTyp,
            @Param("assetTyp") AssetTyp assetTyp,
            @Param("sichtbarkeit") Sichtbarkeit sichtbarkeit,
            @Param("orgStati") Collection<OrgStatus> orgStati);

    @Query("""
            SELECT asset FROM MedienAsset asset
            WHERE asset.entityTyp = :entityTyp
              AND asset.entityId IN :eventIds
              AND asset.assetTyp = :assetTyp
            ORDER BY asset.sortierung ASC
            """)
    List<MedienAsset> findeEventBilder(
            @Param("eventIds") Collection<UUID> eventIds,
            @Param("entityTyp") EntityTyp entityTyp,
            @Param("assetTyp") AssetTyp assetTyp);

    long countByEntityTypAndEntityId(EntityTyp entityTyp, UUID entityId);

    List<MedienAsset> findByEntityTypAndEntityIdAndAssetTypOrderBySortierungAsc(
            EntityTyp entityTyp, UUID entityId, AssetTyp assetTyp);
}

