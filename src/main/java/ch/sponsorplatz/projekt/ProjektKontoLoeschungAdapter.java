package ch.sponsorplatz.projekt;

import ch.sponsorplatz.benutzer.application.KontoLoeschungBeitrag;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Component
public class ProjektKontoLoeschungAdapter implements KontoLoeschungBeitrag {

    private final WatchlistRepository merkliste;
    private final MedienAssetService medien;

    public ProjektKontoLoeschungAdapter(WatchlistRepository merkliste, MedienAssetService medien) {
        this.merkliste = merkliste;
        this.medien = medien;
    }

    @Override
    @Transactional
    public void pseudonymisiere(UUID userId, String email, String anzeigename) {
        merkliste.deleteByUserId(userId);
        medien.findeNachEntity(EntityTyp.USER, userId).stream()
                .map(MedienAsset::getId)
                .forEach(medien::loesche);
    }
}
