package ch.sponsorplatz.vorteilsseite.adapter.out;

import ch.sponsorplatz.projekt.AssetTyp;
import ch.sponsorplatz.projekt.EntityTyp;
import ch.sponsorplatz.projekt.MedienAsset;
import ch.sponsorplatz.projekt.MedienAssetService;
import ch.sponsorplatz.vorteilsseite.application.BeitragFotoView;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeitragFotoPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class VorteilsseiteBeitragFotoAdapter implements VorteilsseiteBeitragFotoPort {

    private final MedienAssetService medien;

    public VorteilsseiteBeitragFotoAdapter(MedienAssetService medien) {
        this.medien = medien;
    }

    @Override
    public List<BeitragFotoView> findeFotos(UUID organisationId) {
        return medien.findeNachEntity(EntityTyp.ORGANISATION, organisationId).stream()
                .filter(this::istBild)
                .map(asset -> new BeitragFotoView(
                        asset.getId(), asset.getDateiname(), "/medien/" + asset.getId()))
                .toList();
    }

    @Override
    public boolean gehoertZuOrganisation(UUID organisationId, UUID fotoId) {
        return medien.findeNachId(fotoId)
                .filter(this::istBild)
                .filter(asset -> asset.getEntityTyp() == EntityTyp.ORGANISATION)
                .filter(asset -> asset.getEntityId().equals(organisationId))
                .isPresent();
    }

    @Override
    public UUID speichereFoto(UUID organisationId, String dateiname, String contentType, byte[] inhalt) {
        return medien.speichereBytes(
                inhalt, dateiname, contentType, EntityTyp.ORGANISATION, organisationId, AssetTyp.GALERIE)
                .getId();
    }

    private boolean istBild(MedienAsset asset) {
        return asset.getContentType() != null && asset.getContentType().startsWith("image/");
    }
}
