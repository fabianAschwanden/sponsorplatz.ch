package ch.sponsorplatz.projekt;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.shared.storage.DateinameBereinigung;
import ch.sponsorplatz.shared.storage.StorageOperationException;
import ch.sponsorplatz.shared.storage.StorageService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collection;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Service für Medien-Assets (Upload, Löschen, Abfragen).
 */
@Service
@Transactional
public class MedienAssetService {

    private static final Logger LOGGER = LoggerFactory.getLogger(MedienAssetService.class);
    private static final long MAX_GROESSE_BYTES = 5 * 1024 * 1024; // 5 MB
    private static final long MAX_DOKUMENT_BYTES = 20 * 1024 * 1024; // 20 MB
    private static final int MAX_ASSETS_PRO_ENTITY = 10;
    private static final Set<String> ERLAUBTE_BILD_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/svg+xml"
    );
    private static final Set<String> ERLAUBTE_EVENT_BILD_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp"
    );
    private static final Set<String> ERLAUBTE_DOKUMENT_TYPES = Set.of(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation", // pptx
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",    // docx
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",          // xlsx
            "application/vnd.ms-powerpoint",  // ppt
            "application/msword",             // doc
            "application/vnd.ms-excel"        // xls
    );
    private static final Map<String, String> DATEIENDUNGEN = Map.ofEntries(
            Map.entry("image/jpeg", "jpg"),
            Map.entry("image/png", "png"),
            Map.entry("image/webp", "webp"),
            Map.entry("image/svg+xml", "svg"),
            Map.entry("application/pdf", "pdf"),
            Map.entry("application/vnd.openxmlformats-officedocument.presentationml.presentation", "pptx"),
            Map.entry("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "docx"),
            Map.entry("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "xlsx"),
            Map.entry("application/vnd.ms-powerpoint", "ppt"),
            Map.entry("application/msword", "doc"),
            Map.entry("application/vnd.ms-excel", "xls"));
    private static final int MAX_DATEINAME_LAENGE = 255;

    private final MedienAssetRepository repository;
    private final StorageService storageService;

    public MedienAssetService(MedienAssetRepository repository, StorageService storageService) {
        this.repository = repository;
        this.storageService = storageService;
    }

    /**
     * Speichert ein hochgeladenes Medien-Asset.
     *
     * @throws IllegalArgumentException bei ungültigem Content-Type, zu grosser Datei, oder Limit erreicht
     */
    /** Wrapper für Controller — gibt nur die neue Asset-ID zurück (ARCH-02). */
    public UUID speichereUndGibId(MultipartFile datei, EntityTyp entityTyp, UUID entityId, AssetTyp assetTyp) {
        return speichere(datei, entityTyp, entityId, assetTyp).getId();
    }

    public MedienAsset speichere(MultipartFile datei, EntityTyp entityTyp, UUID entityId, AssetTyp assetTyp) {
        validiereUpload(datei, entityTyp, entityId, assetTyp);

        String dateiname = DateinameBereinigung.bereinige(
                datei.getOriginalFilename(), MAX_DATEINAME_LAENGE, "datei");

        String pfad = erstelleStoragePfad(entityTyp, entityId, datei.getContentType());
        String gespeicherterPfad = storageService.speichere(datei, pfad);
        registriereBereinigungBeiRollback(gespeicherterPfad, entityTyp, entityId);

        return speichereAsset(erstelleAsset(dateiname, datei.getContentType(), datei.getSize(),
                gespeicherterPfad, entityTyp, entityId, assetTyp), gespeicherterPfad);
    }

    public MedienAsset speichereBytes(byte[] inhalt, String dateiname, String contentType,
                                      EntityTyp entityTyp, UUID entityId, AssetTyp assetTyp) {
        validiereBytes(inhalt, contentType, entityTyp, entityId, assetTyp);
        String bereinigterDateiname = DateinameBereinigung.bereinige(
                dateiname, MAX_DATEINAME_LAENGE, "datei");

        String gespeicherterPfad = storageService.speichereBytes(
                inhalt, contentType, erstelleStoragePfad(entityTyp, entityId, contentType));
        registriereBereinigungBeiRollback(gespeicherterPfad, entityTyp, entityId);

        return speichereAsset(erstelleAsset(bereinigterDateiname, contentType, inhalt.length,
                gespeicherterPfad, entityTyp, entityId, assetTyp), gespeicherterPfad);
    }

    /**
     * Löscht ein Asset aus DB und Storage.
     */
    public void loesche(UUID assetId) {
        MedienAsset asset = repository.findById(assetId)
                .orElseThrow(() -> new IllegalArgumentException("Asset nicht gefunden: " + assetId));
        repository.delete(asset);
        registriereLoeschungNachCommit(
                asset.getEntityTyp(), asset.getEntityId(), asset.getId(), asset.getStoragePfad());
    }

    public void loescheNachEntity(EntityTyp entityTyp, UUID entityId) {
        findeNachEntity(entityTyp, entityId).stream()
                .map(MedienAsset::getId)
                .forEach(this::loesche);
    }

    @Transactional(readOnly = true)
    public List<MedienAsset> findeNachEntity(EntityTyp entityTyp, UUID entityId) {
        return repository.findByEntityTypAndEntityIdOrderBySortierungAsc(entityTyp, entityId);
    }

    /**
     * Splittet die Assets einer Entity in Bilder (Cover/Galerie/Profilbild/…)
     * und Anhänge (PDFs/Office-Dokumente) — Controller braucht keine
     * Entity-Liste mehr durchzustreamen (ARCH-02).
     */
    @Transactional(readOnly = true)
    public BilderUndAnhaenge findeBilderUndAnhaengeViews(EntityTyp entityTyp, UUID entityId) {
        List<MedienAsset> alle = findeNachEntity(entityTyp, entityId);
        List<MedienAssetView> bilder = MedienAssetView.von(alle.stream()
                .filter(m -> m.getAssetTyp() != AssetTyp.ANHANG).toList());
        List<MedienAssetView> anhaenge = MedienAssetView.von(alle.stream()
                .filter(m -> m.getAssetTyp() == AssetTyp.ANHANG).toList());
        return new BilderUndAnhaenge(bilder, anhaenge);
    }

    /** Tuple aus den beiden Asset-Typ-Listen, die der ProjektController braucht. */
    public record BilderUndAnhaenge(List<MedienAssetView> bilder, List<MedienAssetView> anhaenge) {}

    /** Asset-Daten für die HTTP-Auslieferung — Controller braucht keine Entity (ARCH-02). */
    @Transactional(readOnly = true)
    public AuslieferungsSnapshot findeAuslieferungsSnapshot(UUID id) {
        return repository.findById(id)
                .map(a -> new AuslieferungsSnapshot(
                        a.getStoragePfad(), a.getContentType(), a.getDateiname(), a.getEntityTyp(), a.getEntityId()))
                .orElseThrow(() -> new ch.sponsorplatz.shared.exception.NotFoundException(
                        "Medien-Asset nicht gefunden: " + id));
    }

    public record AuslieferungsSnapshot(
            String storagePfad, String contentType, String dateiname, EntityTyp entityTyp, UUID entityId) {}

    /** Berechtigungs-Snapshot für den Lösch-Endpoint (ARCH-02). */
    @Transactional(readOnly = true)
    public BerechtigungsSnapshot findeBerechtigungsSnapshot(UUID id) {
        return repository.findById(id)
                .map(a -> new BerechtigungsSnapshot(a.getEntityTyp(), a.getEntityId()))
                .orElseThrow(() -> new ch.sponsorplatz.shared.exception.NotFoundException(
                        "Medien-Asset nicht gefunden: " + id));
    }

    public record BerechtigungsSnapshot(EntityTyp entityTyp, UUID entityId) {}

    @Transactional(readOnly = true)
    public Optional<MedienAsset> findeCover(EntityTyp entityTyp, UUID entityId) {
        return repository.findFirstByEntityTypAndEntityIdAndAssetTypOrderBySortierungAsc(
                entityTyp, entityId, AssetTyp.COVER);
    }

    @Transactional(readOnly = true)
    public List<MedienAsset> findeOeffentlicheProjektCovers(Collection<UUID> projektIds) {
        if (projektIds == null || projektIds.isEmpty()) {
            return List.of();
        }
        return repository.findeOeffentlicheProjektCovers(
                projektIds, EntityTyp.PROJEKT, AssetTyp.COVER, Sichtbarkeit.OEFFENTLICH, OrgStatus.SICHTBAR);
    }

    @Transactional(readOnly = true)
    public List<MedienAsset> findeEventBilder(Collection<UUID> eventIds) {
        if (eventIds == null || eventIds.isEmpty()) {
            return List.of();
        }
        return repository.findeEventBilder(eventIds, EntityTyp.EVENT, AssetTyp.COVER);
    }

    /**
     * Liefert den Auslieferungs-Pfad des Cover-Assets — Controller braucht
     * keinen Entity-Zugriff (ARCH-02). Returns {@code Optional.empty()} wenn
     * keine Cover-Datei vorhanden.
     */
    @Transactional(readOnly = true)
    public Optional<String> findeCoverUrl(EntityTyp entityTyp, UUID entityId) {
        return findeCover(entityTyp, entityId).map(a -> "/medien/" + a.getId());
    }

    /**
     * Liefert den Auslieferungs-Pfad des Logo-Assets (AssetTyp.LOGO). Pro Entity
     * gilt das erste nach Sortierung — Logos werden nicht als Galerie gepflegt,
     * also faktisch das einzige. {@code Optional.empty()} wenn kein Logo da.
     */
    @Transactional(readOnly = true)
    public Optional<String> findeLogoUrl(EntityTyp entityTyp, UUID entityId) {
        return repository.findFirstByEntityTypAndEntityIdAndAssetTypOrderBySortierungAsc(
                        entityTyp, entityId, AssetTyp.LOGO)
                .map(a -> "/medien/" + a.getId());
    }

    /** View-Variante von {@link #findeAnhaenge} (ARCH-02). */
    @Transactional(readOnly = true)
    public List<MedienAssetView> findeAnhaengeViews(EntityTyp entityTyp, UUID entityId) {
        return MedienAssetView.von(findeAnhaenge(entityTyp, entityId));
    }

    /** View-Variante von {@link #findeGalerie} (ARCH-02). */
    @Transactional(readOnly = true)
    public List<MedienAssetView> findeGalerieViews(EntityTyp entityTyp, UUID entityId) {
        return MedienAssetView.von(findeGalerie(entityTyp, entityId));
    }

    @Transactional(readOnly = true)
    public Optional<MedienAsset> findeNachId(UUID id) {
        return repository.findById(id);
    }

    /** Findet alle Anhänge (Dokumente) eines Projekts — für die öffentliche Ansicht. */
    @Transactional(readOnly = true)
    public List<MedienAsset> findeAnhaenge(EntityTyp entityTyp, UUID entityId) {
        return repository.findByEntityTypAndEntityIdAndAssetTypOrderBySortierungAsc(
                entityTyp, entityId, AssetTyp.ANHANG);
    }

    /** Findet alle Galerie-Bilder eines Projekts — für die öffentliche Bildanzeige. */
    @Transactional(readOnly = true)
    public List<MedienAsset> findeGalerie(EntityTyp entityTyp, UUID entityId) {
        return repository.findByEntityTypAndEntityIdAndAssetTypOrderBySortierungAsc(
                entityTyp, entityId, AssetTyp.GALERIE);
    }

    private void validiereUpload(MultipartFile datei, EntityTyp entityTyp, UUID entityId, AssetTyp assetTyp) {
        if (datei == null || datei.isEmpty()) {
            throw new IllegalArgumentException("Keine Datei hochgeladen");
        }
        validiereContentTypeUndGroesse(datei.getContentType(), datei.getSize(), entityTyp, entityId, assetTyp);
    }

    private MedienAsset speichereAsset(MedienAsset asset, String storagePfad) {
        try {
            return repository.save(asset);
        } catch (RuntimeException | Error fehler) {
            if (!TransactionSynchronizationManager.isSynchronizationActive()) {
                try {
                    storageService.loesche(storagePfad);
                } catch (RuntimeException bereinigungsFehler) {
                    fehler.addSuppressed(bereinigungsFehler);
                }
            }
            throw fehler;
        }
    }

    private void registriereBereinigungBeiRollback(String storagePfad, EntityTyp entityTyp, UUID entityId) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_UNKNOWN) {
                    LOGGER.warn("Neue Medien-Datei für Entity-Typ {} mit Entity-ID {} bleibt bei unbekanntem "
                            + "Transaktionsstatus bestehen.", entityTyp, entityId);
                    return;
                }
                if (status != STATUS_ROLLED_BACK) {
                    return;
                }
                try {
                    storageService.loesche(storagePfad);
                } catch (RuntimeException fehler) {
                    LOGGER.error("Neue Medien-Datei für Entity-Typ {} mit Entity-ID {} konnte nach Rollback "
                            + "nicht bereinigt werden ({}).",
                            entityTyp, entityId, ursacheKlasse(fehler));
                }
            }
        });
    }

    private void registriereLoeschungNachCommit(
            EntityTyp entityTyp, UUID entityId, UUID assetId, String storagePfad) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            storageService.loesche(storagePfad);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    storageService.loesche(storagePfad);
                } catch (RuntimeException fehler) {
                    if (fehler instanceof IllegalArgumentException) {
                        LOGGER.warn("Medien-Datei für Entity-Typ {} mit Entity-ID {} und Asset-ID {} konnte nach "
                                        + "Commit nicht entfernt werden ({}).",
                                entityTyp, entityId, assetId, ursacheKlasse(fehler));
                        return;
                    }
                    LOGGER.error("Medien-Datei für Entity-Typ {} mit Entity-ID {} und Asset-ID {} konnte nach "
                                    + "Commit nicht entfernt werden ({}).",
                            entityTyp, entityId, assetId, ursacheKlasse(fehler));
                }
            }
        });
    }

    private String ursacheKlasse(RuntimeException fehler) {
        if (fehler instanceof StorageOperationException storageFehler) {
            return storageFehler.ursacheKlasse().getSimpleName();
        }
        Throwable ursache = fehler.getCause();
        return (ursache == null ? fehler : ursache).getClass().getSimpleName();
    }

    private void validiereBytes(byte[] inhalt, String contentType, EntityTyp entityTyp, UUID entityId,
                                AssetTyp assetTyp) {
        if (inhalt == null || inhalt.length == 0) {
            throw new IllegalArgumentException("Keine Datei hochgeladen");
        }
        validiereContentTypeUndGroesse(contentType, inhalt.length, entityTyp, entityId, assetTyp);
    }

    private void validiereContentTypeUndGroesse(String contentType, long groesse,
                                                 EntityTyp entityTyp, UUID entityId, AssetTyp assetTyp) {
        boolean istEventbild = entityTyp == EntityTyp.EVENT;
        if (istEventbild && assetTyp != AssetTyp.COVER) {
            throw new IllegalArgumentException("Ein Anlass kann nur ein Titelbild erhalten.");
        }
        boolean istBild = contentType != null
                && (istEventbild ? ERLAUBTE_EVENT_BILD_TYPES : ERLAUBTE_BILD_TYPES).contains(contentType);
        boolean istDokument = !istEventbild
                && contentType != null && ERLAUBTE_DOKUMENT_TYPES.contains(contentType);
        if (!istBild && !istDokument) {
            throw new IllegalArgumentException(
                    istEventbild
                            ? "Erlaubt sind nur JPG-, PNG- oder WebP-Bilder."
                            : "Ungültiger Dateityp: "
                                    + (contentType == null || contentType.isBlank() ? "nicht erkannt" : contentType)
                                    + ". Erlaubt: Bilder (JPEG, PNG, WebP) oder Dokumente (PDF, PPTX, DOCX, XLSX)");
        }
        long maxBytes = istDokument ? MAX_DOKUMENT_BYTES : MAX_GROESSE_BYTES;
        if (groesse > maxBytes) {
            throw new IllegalArgumentException(
                    "Datei zu gross (max. " + (maxBytes / 1024 / 1024) + " MB)");
        }
        long anzahl = repository.countByEntityTypAndEntityId(entityTyp, entityId);
        if (anzahl >= MAX_ASSETS_PRO_ENTITY) {
            throw new IllegalArgumentException("Maximum von " + MAX_ASSETS_PRO_ENTITY + " Medien pro Entity erreicht");
        }
    }

    private String erstelleStoragePfad(EntityTyp entityTyp, UUID entityId, String contentType) {
        String dateiendung = DATEIENDUNGEN.get(contentType);
        if (dateiendung == null) {
            throw new IllegalArgumentException("Ungültiger Dateityp: " + contentType);
        }
        return entityTyp.name().toLowerCase(Locale.ROOT) + "/" + entityId + "/"
                + UUID.randomUUID() + "." + dateiendung;
    }

    private MedienAsset erstelleAsset(String dateiname, String contentType, long groesseBytes,
                                      String storagePfad, EntityTyp entityTyp, UUID entityId, AssetTyp assetTyp) {
        MedienAsset asset = new MedienAsset();
        asset.setDateiname(dateiname);
        asset.setContentType(contentType);
        asset.setGroesseBytes(groesseBytes);
        asset.setStoragePfad(storagePfad);
        asset.setEntityTyp(entityTyp);
        asset.setEntityId(entityId);
        asset.setAssetTyp(assetTyp);
        return asset;
    }
}

