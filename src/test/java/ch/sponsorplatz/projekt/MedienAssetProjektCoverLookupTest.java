package ch.sponsorplatz.projekt;

import ch.sponsorplatz.shared.medien.ProjektCoverLookup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MedienAssetProjektCoverLookupTest {

    @Mock private MedienAssetService medienAssetService;

    @Test
    void liefertErstesCoverNurFuerOeffentlicheProjekteInEinerAbfrage() {
        UUID oeffentlich = UUID.randomUUID();
        UUID ohneCover = UUID.randomUUID();
        UUID nichtOeffentlich = UUID.randomUUID();
        List<UUID> projektIds = List.of(oeffentlich, ohneCover, nichtOeffentlich);
        UUID erstesCoverId = UUID.randomUUID();
        UUID spaeteresCoverId = UUID.randomUUID();
        when(medienAssetService.findeOeffentlicheProjektCovers(projektIds))
                .thenReturn(List.of(
                        cover(erstesCoverId, oeffentlich, 1),
                        cover(spaeteresCoverId, oeffentlich, 2)));
        ProjektCoverLookup lookup = new MedienAssetProjektCoverLookup(medienAssetService);

        Map<UUID, String> urls = lookup.findeCoverUrls(projektIds);

        assertThat(urls).containsOnlyKeys(oeffentlich)
                .containsEntry(oeffentlich, "/medien/" + erstesCoverId);
        verify(medienAssetService).findeOeffentlicheProjektCovers(projektIds);
    }

    @Test
    void leereProjektlisteErgibtLeereMapOhneAbfragen() {
        ProjektCoverLookup lookup = new MedienAssetProjektCoverLookup(medienAssetService);

        assertThat(lookup.findeCoverUrls(List.of())).isEmpty();
    }

    private MedienAsset cover(UUID coverId, UUID projektId, int sortierung) {
        MedienAsset cover = new MedienAsset();
        cover.setId(coverId);
        cover.setEntityId(projektId);
        cover.setSortierung(sortierung);
        return cover;
    }
}
