package ch.sponsorplatz.projekt;

import ch.sponsorplatz.benutzer.AppUserService;
import ch.sponsorplatz.organisation.AccessControl;
import ch.sponsorplatz.organisation.OrganisationService;
import ch.sponsorplatz.shared.storage.lokal.LokalerStorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MedienControllerStorageTest {

    @TempDir
    Path tempDir;

    @Test
    void uploadAuslieferungUndLoeschenBleibenMitUnsicheremNamenImSpeicher() throws Exception {
        UUID organisationId = UUID.randomUUID();
        UUID assetId = UUID.randomUUID();
        byte[] inhalt = new byte[]{1, 2, 3};
        String uploadName = "../../../../ausserhalb.png";
        Path basis = tempDir.resolve("uploads");
        AtomicReference<MedienAsset> gespeichertesAsset = new AtomicReference<>();
        MedienAssetRepository repository = mock(MedienAssetRepository.class);
        when(repository.countByEntityTypAndEntityId(EntityTyp.ORGANISATION, organisationId)).thenReturn(0L);
        when(repository.save(any(MedienAsset.class))).thenAnswer(aufruf -> {
            MedienAsset asset = aufruf.getArgument(0);
            asset.setId(assetId);
            gespeichertesAsset.set(asset);
            return asset;
        });
        when(repository.findById(assetId)).thenAnswer(aufruf -> Optional.ofNullable(gespeichertesAsset.get()));

        LokalerStorageService storage = new LokalerStorageService(basis.toString());
        MedienAssetService medien = new MedienAssetService(repository, storage);
        OrganisationService organisationen = mock(OrganisationService.class);
        AccessControl zugriff = mock(AccessControl.class);
        TestingAuthenticationToken auth = new TestingAuthenticationToken("beispiel@example.test", "n/a");
        when(organisationen.findeIdNachSlug("beispiel")).thenReturn(organisationId);
        when(organisationen.findeSlugNachId(organisationId)).thenReturn(Optional.of("beispiel"));
        when(zugriff.kannOrgEditierenNachSlug("beispiel", auth)).thenReturn(true);
        when(zugriff.kannOrgSehenNachSlug("beispiel", auth)).thenReturn(true);
        MedienController controller = new MedienController(
                medien, storage, mock(ProjektService.class), mock(EventService.class),
                organisationen, zugriff, mock(AppUserService.class));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        MockMultipartFile datei = new MockMultipartFile("datei", uploadName, "image/png", inhalt);

        mockMvc.perform(multipart("/organisationen/beispiel/medien")
                        .file(datei)
                        .param("assetTyp", "LOGO")
                        .principal(auth))
                .andExpect(status().is3xxRedirection());

        MedienAsset asset = gespeichertesAsset.get();
        assertThat(asset.getDateiname()).isEqualTo("ausserhalb.png");
        assertThat(asset.getStoragePfad()).matches(
                "organisation/" + organisationId + "/[0-9a-f-]{36}\\.png");
        Path gespeicherteDatei = basis.resolve(asset.getStoragePfad());
        assertThat(gespeicherteDatei).exists();
        assertThat(tempDir.resolve("ausserhalb.png")).doesNotExist();

        mockMvc.perform(get("/medien/{id}", assetId).principal(auth))
                .andExpect(status().isOk())
                .andExpect(content().bytes(inhalt));

        mockMvc.perform(post("/medien/{id}/loeschen", assetId).principal(auth))
                .andExpect(status().is3xxRedirection());

        assertThat(gespeicherteDatei).doesNotExist();
        verify(repository).delete(asset);
    }
}
