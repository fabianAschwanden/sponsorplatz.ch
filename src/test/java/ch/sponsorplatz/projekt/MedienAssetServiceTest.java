package ch.sponsorplatz.projekt;
import ch.sponsorplatz.shared.storage.StorageService;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.Optional;
import java.util.List;
import java.util.UUID;
import java.io.IOException;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class MedienAssetServiceTest {

    @Mock private MedienAssetRepository repository;
    @Mock private StorageService storageService;

    private MedienAssetService service;

    @BeforeEach
    void setUp() {
        service = new MedienAssetService(repository, storageService);
    }

    /** MA-01: Speichern mit gültigem JPEG funktioniert. */
    @Test
    void speichernMitGueltigemJpegErfolgreich() {
        MockMultipartFile datei = new MockMultipartFile(
                "datei", "bild.jpg", "image/jpeg", new byte[1024]);
        UUID entityId = UUID.randomUUID();

        when(repository.countByEntityTypAndEntityId(EntityTyp.PROJEKT, entityId)).thenReturn(0L);
        when(storageService.speichere(any(), anyString())).thenReturn("projekt/" + entityId + "/bild.jpg");
        when(repository.save(any(MedienAsset.class))).thenAnswer(inv -> inv.getArgument(0));

        MedienAsset asset = service.speichere(datei, EntityTyp.PROJEKT, entityId, AssetTyp.COVER);

        assertThat(asset.getDateiname()).isEqualTo("bild.jpg");
        assertThat(asset.getContentType()).isEqualTo("image/jpeg");
        assertThat(asset.getAssetTyp()).isEqualTo(AssetTyp.COVER);
        verify(storageService).speichere(any(), anyString());
    }

    @Test
    void dateinameBestimmtWederStoragePfadNochUnguereinigteMetadaten() {
        UUID entityId = UUID.randomUUID();
        when(repository.save(any(MedienAsset.class))).thenAnswer(inv -> inv.getArgument(0));
        when(storageService.speichere(any(), anyString())).thenAnswer(inv -> inv.getArgument(1));
        when(storageService.speichereBytes(any(byte[].class), anyString(), anyString()))
                .thenAnswer(inv -> inv.getArgument(2));

        List<String> dateinamen = List.of(
                "../bild.jpg",
                "..\\bild.jpg",
                "/tmp/bild.jpg",
                "zeile\nbild.png",
                "x".repeat(500),
                "");
        List<String> bereinigt = List.of(
                "bild.jpg",
                "bild.jpg",
                "bild.jpg",
                "zeilebild.png",
                "x".repeat(255),
                "datei");

        for (int i = 0; i < dateinamen.size(); i++) {
            MockMultipartFile datei = new MockMultipartFile(
                    "datei", dateinamen.get(i), "image/png", new byte[]{1});

            MedienAsset asset = service.speichere(datei, EntityTyp.PROJEKT, entityId, AssetTyp.COVER);

            assertThat(asset.getDateiname()).isEqualTo(bereinigt.get(i));
            assertThat(asset.getStoragePfad())
                    .matches("projekt/" + entityId + "/[0-9a-f-]{36}\\.png");

            MedienAsset bytesAsset = service.speichereBytes(
                    new byte[]{1}, dateinamen.get(i), "image/png", EntityTyp.PROJEKT, entityId, AssetTyp.COVER);

            assertThat(bytesAsset.getDateiname()).isEqualTo(bereinigt.get(i));
            assertThat(bytesAsset.getStoragePfad())
                    .matches("projekt/" + entityId + "/[0-9a-f-]{36}\\.png");
        }
    }

    @Test
    void eventbildMitPfadteilenImDateinamenBleibtUnterEntityStoragePfad() {
        UUID eventId = UUID.randomUUID();
        when(repository.countByEntityTypAndEntityId(EntityTyp.EVENT, eventId)).thenReturn(0L);
        when(storageService.speichere(any(), anyString())).thenAnswer(inv -> inv.getArgument(1));
        when(repository.save(any(MedienAsset.class))).thenAnswer(inv -> inv.getArgument(0));
        MockMultipartFile datei = new MockMultipartFile(
                "datei", "../../../../ausserhalb.png", "image/png", new byte[] {1});

        MedienAsset bild = service.speichere(datei, EntityTyp.EVENT, eventId, AssetTyp.COVER);

        assertThat(bild.getDateiname()).isEqualTo("ausserhalb.png");
        assertThat(bild.getStoragePfad())
                .matches("event/" + eventId + "/[0-9a-f-]{36}\\.png");
    }

    /** MA-02: Ungültiger Content-Type wird abgelehnt. */
    @Test
    void speichernMitUngueltigemContentTypeWirft() {
        // ZIP ist weder Bild- noch Dokument-Whitelist (Bilder: JPEG/PNG/WebP,
        // Dokumente: PDF/PPTX/DOCX/XLSX). PDF wäre seit Anhang-Feature erlaubt.
        MockMultipartFile datei = new MockMultipartFile(
                "datei", "archive.zip", "application/zip", new byte[100]);

        assertThatThrownBy(() -> service.speichere(datei, EntityTyp.PROJEKT, UUID.randomUUID(), AssetTyp.COVER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Ungültiger Dateityp");
    }

    @Test
    void speichernOhneContentTypeZeigtNormaleDateitypMeldung() {
        MockMultipartFile datei = new MockMultipartFile(
                "datei", "bild.png", null, new byte[] {1});

        assertThatThrownBy(() -> service.speichere(datei, EntityTyp.PROJEKT, UUID.randomUUID(), AssetTyp.COVER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Dateityp")
                .hasMessageNotContaining("null");
    }

    /** MA-02b: SVG ist als Bild-Typ erlaubt (Org-Logo-Upload). */
    @Test
    void speichernSvgWirdAkzeptiert() {
        MockMultipartFile datei = new MockMultipartFile(
                "datei", "logo.svg", "image/svg+xml",
                "<svg xmlns='http://www.w3.org/2000/svg'></svg>".getBytes());
        UUID entityId = UUID.randomUUID();
        when(repository.countByEntityTypAndEntityId(EntityTyp.ORGANISATION, entityId)).thenReturn(0L);
        when(storageService.speichere(any(), anyString())).thenReturn("organisation/" + entityId + "/logo.svg");
        when(repository.save(any(MedienAsset.class))).thenAnswer(inv -> inv.getArgument(0));

        MedienAsset asset = service.speichere(datei, EntityTyp.ORGANISATION, entityId, AssetTyp.LOGO);

        assertThat(asset.getContentType()).isEqualTo("image/svg+xml");
        assertThat(asset.getAssetTyp()).isEqualTo(AssetTyp.LOGO);
    }

    @Test
    void anlassbildErlaubtRasterbilderUndLehntSvgUndDokumenteAb() {
        UUID eventId = UUID.randomUUID();
        when(repository.countByEntityTypAndEntityId(EntityTyp.EVENT, eventId)).thenReturn(0L);
        when(storageService.speichere(any(), anyString())).thenReturn("event/" + eventId + "/bild.jpg");
        when(repository.save(any(MedienAsset.class))).thenAnswer(inv -> inv.getArgument(0));

        for (String contentType : List.of("image/jpeg", "image/png", "image/webp")) {
            MockMultipartFile bild = new MockMultipartFile(
                    "datei", "bild", contentType, new byte[100]);
            assertThat(service.speichere(bild, EntityTyp.EVENT, eventId, AssetTyp.COVER).getEntityTyp())
                    .isEqualTo(EntityTyp.EVENT);
        }
        for (String contentType : List.of("image/svg+xml", "application/pdf")) {
            MockMultipartFile datei = new MockMultipartFile("datei", "datei", contentType, new byte[100]);
            assertThatThrownBy(() -> service.speichere(datei, EntityTyp.EVENT, eventId, AssetTyp.COVER))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void anlassbildUeberFuenfMbWirdAbgelehnt() {
        MockMultipartFile datei = new MockMultipartFile(
                "datei", "gross.png", "image/png", new byte[5 * 1024 * 1024 + 1]);

        assertThatThrownBy(() -> service.speichere(datei, EntityTyp.EVENT, UUID.randomUUID(), AssetTyp.COVER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("5 MB");
    }

    @Test
    void speichertDemoBytesUeberStorageService() {
        byte[] inhalt = "<svg/>".getBytes();
        UUID entityId = UUID.randomUUID();
        when(repository.countByEntityTypAndEntityId(EntityTyp.PROJEKT, entityId)).thenReturn(0L);
        when(storageService.speichereBytes(eq(inhalt), eq("image/svg+xml"), anyString()))
                .thenAnswer(inv -> inv.getArgument(2));
        when(repository.save(any(MedienAsset.class))).thenAnswer(inv -> inv.getArgument(0));

        MedienAsset asset = service.speichereBytes(
                inhalt, "demo.svg", "image/svg+xml", EntityTyp.PROJEKT, entityId, AssetTyp.COVER);

        assertThat(asset.getDateiname()).isEqualTo("demo.svg");
        assertThat(asset.getContentType()).isEqualTo("image/svg+xml");
        assertThat(asset.getGroesseBytes()).isEqualTo(inhalt.length);
        assertThat(asset.getEntityTyp()).isEqualTo(EntityTyp.PROJEKT);
        assertThat(asset.getEntityId()).isEqualTo(entityId);
        assertThat(asset.getAssetTyp()).isEqualTo(AssetTyp.COVER);
        assertThat(asset.getStoragePfad()).matches("projekt/" + entityId + "/[0-9a-f-]{36}\\.svg");
        verify(storageService).speichereBytes(eq(inhalt), eq("image/svg+xml"), anyString());
    }

    /** MA-03: Datei über 5 MB wird abgelehnt. */
    @Test
    void speichernZuGrossWirft() {
        byte[] grosseDatei = new byte[6 * 1024 * 1024];
        MockMultipartFile datei = new MockMultipartFile(
                "datei", "gross.jpg", "image/jpeg", grosseDatei);

        assertThatThrownBy(() -> service.speichere(datei, EntityTyp.PROJEKT, UUID.randomUUID(), AssetTyp.COVER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("5 MB");
    }

    /** MA-04: Limit von 10 Assets pro Entity. */
    @Test
    void speichernBeiLimitErreichtWirft() {
        MockMultipartFile datei = new MockMultipartFile(
                "datei", "bild.png", "image/png", new byte[100]);
        UUID entityId = UUID.randomUUID();

        when(repository.countByEntityTypAndEntityId(EntityTyp.PROJEKT, entityId)).thenReturn(10L);

        assertThatThrownBy(() -> service.speichere(datei, EntityTyp.PROJEKT, entityId, AssetTyp.GALERIE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Maximum");
    }

    /** MA-05: Löschen entfernt aus DB und Storage. */
    @Test
    void loeschenEntferntAusDbUndStorage() {
        MedienAsset asset = new MedienAsset();
        asset.setId(UUID.randomUUID());
        asset.setStoragePfad("projekt/123/bild.jpg");
        when(repository.findById(asset.getId())).thenReturn(Optional.of(asset));

        service.loesche(asset.getId());

        verify(storageService).loesche("projekt/123/bild.jpg");
        verify(repository).delete(asset);
    }

    @Test
    void loescheNachEntityEntferntAnlassbildAusDbUndStorage() {
        UUID eventId = UUID.randomUUID();
        MedienAsset bild = new MedienAsset();
        bild.setId(UUID.randomUUID());
        bild.setEntityTyp(EntityTyp.EVENT);
        bild.setEntityId(eventId);
        bild.setAssetTyp(AssetTyp.COVER);
        bild.setStoragePfad("event/" + eventId + "/bild.jpg");
        when(repository.findByEntityTypAndEntityIdOrderBySortierungAsc(EntityTyp.EVENT, eventId))
                .thenReturn(List.of(bild));
        when(repository.findById(bild.getId())).thenReturn(Optional.of(bild));

        service.loescheNachEntity(EntityTyp.EVENT, eventId);

        verify(storageService).loesche(bild.getStoragePfad());
        verify(repository).delete(bild);
    }

    @Test
    void fehlgeschlageneLoeschungNachCommitWirftNichtUndProtokolliertNurKennungen() {
        UUID entityId = UUID.randomUUID();
        UUID assetId = UUID.randomUUID();
        String storagePfad = "event/" + entityId + "/privater-name.png";
        MedienAsset bild = new MedienAsset();
        bild.setId(assetId);
        bild.setEntityTyp(EntityTyp.EVENT);
        bild.setEntityId(entityId);
        bild.setStoragePfad(storagePfad);
        when(repository.findById(assetId)).thenReturn(Optional.of(bild));
        org.mockito.Mockito.doThrow(new RuntimeException("Nicht löschbar", new IOException("Dateisystemfehler")))
                .when(storageService).loesche(storagePfad);
        Logger logger = (Logger) LoggerFactory.getLogger(MedienAssetService.class);
        ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        try {
            TransactionSynchronizationManager.initSynchronization();
            service.loesche(assetId);
            List<TransactionSynchronization> synchronizations =
                    TransactionSynchronizationManager.getSynchronizations();
            assertThatCode(() -> synchronizations.forEach(TransactionSynchronization::afterCommit))
                    .doesNotThrowAnyException();
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            logger.detachAppender(appender);
        }

        verify(repository).delete(bild);
        assertThat(appender.list)
                .anySatisfy(eintrag -> {
                    assertThat(eintrag.getLevel()).isEqualTo(Level.ERROR);
                    assertThat(eintrag.getFormattedMessage())
                            .contains(EntityTyp.EVENT.name(), entityId.toString(), assetId.toString())
                            .contains(IOException.class.getSimpleName())
                            .doesNotContain("privater-name.png", storagePfad);
                });
    }

    @Test
    void bestandszeileMitAbgelehntemPfadWirdGeloeschtUndNurMitKennungenGewarnt() {
        UUID entityId = UUID.randomUUID();
        UUID assetId = UUID.randomUUID();
        String storagePfad = "../nicht-erlaubt/privater-name.png";
        MedienAsset bild = new MedienAsset();
        bild.setId(assetId);
        bild.setEntityTyp(EntityTyp.EVENT);
        bild.setEntityId(entityId);
        bild.setStoragePfad(storagePfad);
        when(repository.findById(assetId)).thenReturn(Optional.of(bild));
        org.mockito.Mockito.doThrow(new IllegalArgumentException("Abgelehnter Pfad: " + storagePfad))
                .when(storageService).loesche(storagePfad);
        Logger logger = (Logger) LoggerFactory.getLogger(MedienAssetService.class);
        ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        try {
            TransactionSynchronizationManager.initSynchronization();
            service.loesche(assetId);
            TransactionSynchronizationManager.getSynchronizations().forEach(
                    TransactionSynchronization::afterCommit);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            logger.detachAppender(appender);
        }

        verify(repository).delete(bild);
        verify(storageService).loesche(storagePfad);
        assertThat(appender.list)
                .anySatisfy(eintrag -> {
                    assertThat(eintrag.getLevel()).isEqualTo(Level.WARN);
                    assertThat(eintrag.getFormattedMessage())
                            .contains(EntityTyp.EVENT.name(), entityId.toString(), assetId.toString())
                            .doesNotContain("privater-name.png", storagePfad);
                });
    }

    @Test
    void unklarerTransaktionsstatusLoeschtNeueDateiNichtUndProtokolliertWarnung() {
        UUID entityId = UUID.randomUUID();
        String storagePfad = "event/" + entityId + "/bild.png";
        when(repository.countByEntityTypAndEntityId(EntityTyp.EVENT, entityId)).thenReturn(0L);
        when(storageService.speichere(any(), anyString())).thenReturn(storagePfad);
        when(repository.save(any(MedienAsset.class))).thenAnswer(inv -> inv.getArgument(0));
        Logger logger = (Logger) LoggerFactory.getLogger(MedienAssetService.class);
        ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        try {
            TransactionSynchronizationManager.initSynchronization();
            service.speichere(new MockMultipartFile("datei", "bild.png", "image/png", new byte[] {1}),
                    EntityTyp.EVENT, entityId, AssetTyp.COVER);

            TransactionSynchronizationManager.getSynchronizations().forEach(
                    synchronization -> synchronization.afterCompletion(TransactionSynchronization.STATUS_UNKNOWN));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            logger.detachAppender(appender);
        }

        verify(storageService, never()).loesche(storagePfad);
        assertThat(appender.list)
                .anySatisfy(eintrag -> {
                    assertThat(eintrag.getLevel()).isEqualTo(Level.WARN);
                    assertThat(eintrag.getFormattedMessage())
                            .contains(entityId.toString())
                            .doesNotContain(storagePfad, "bild.png");
                });
    }

    @Test
    void findeCoversLaedtMehrereEntitiesInEinerAbfrage() {
        List<UUID> projektIds = List.of(UUID.randomUUID(), UUID.randomUUID());
        List<MedienAsset> covers = List.of(new MedienAsset(), new MedienAsset());
        when(repository.findeOeffentlicheProjektCovers(
                projektIds, EntityTyp.PROJEKT, AssetTyp.COVER, Sichtbarkeit.OEFFENTLICH,
                ch.sponsorplatz.organisation.OrgStatus.SICHTBAR)).thenReturn(covers);

        assertThat(service.findeOeffentlicheProjektCovers(projektIds)).isSameAs(covers);

        verify(repository).findeOeffentlicheProjektCovers(
                projektIds, EntityTyp.PROJEKT, AssetTyp.COVER, Sichtbarkeit.OEFFENTLICH,
                ch.sponsorplatz.organisation.OrgStatus.SICHTBAR);
    }

    @Test
    void findeCoversMitLeererListeFragtRepositoryNichtAb() {
        assertThat(service.findeOeffentlicheProjektCovers(List.of())).isEmpty();

        org.mockito.Mockito.verifyNoInteractions(repository);
    }

    @Test
    void findeEventBilderFragtAlleEventsGemeinsamAb() {
        List<UUID> eventIds = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        List<MedienAsset> bilder = List.of(new MedienAsset());
        when(repository.findeEventBilder(eventIds, EntityTyp.EVENT, AssetTyp.COVER)).thenReturn(bilder);

        assertThat(service.findeEventBilder(eventIds)).isSameAs(bilder);

        verify(repository).findeEventBilder(eventIds, EntityTyp.EVENT, AssetTyp.COVER);
    }

    @Test
    void findeEventBilderMitLeererListeFragtRepositoryNichtAb() {
        assertThat(service.findeEventBilder(List.of())).isEmpty();

        org.mockito.Mockito.verifyNoInteractions(repository);
    }

    /** MA-06: Leere Datei wird abgelehnt. */
    @Test
    void speichernLeereDateiWirft() {
        MockMultipartFile datei = new MockMultipartFile(
                "datei", "leer.jpg", "image/jpeg", new byte[0]);

        assertThatThrownBy(() -> service.speichere(datei, EntityTyp.PROJEKT, UUID.randomUUID(), AssetTyp.COVER))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

