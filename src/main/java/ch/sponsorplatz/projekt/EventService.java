package ch.sponsorplatz.projekt;

import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.shared.exception.NotFoundException;
import ch.sponsorplatz.shared.util.SlugGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Service fuer Vereins-Events (CRUD + kommende Events fuer Dashboard).
 */
@Service
@Transactional
public class EventService {

    private final EventRepository repository;
    private final OrganisationRepository orgRepository;
    private final SlugGenerator slugGenerator;
    private final MedienAssetService medienAssetService;

    public EventService(EventRepository repository, OrganisationRepository orgRepository,
                        SlugGenerator slugGenerator, MedienAssetService medienAssetService) {
        this.repository = repository;
        this.orgRepository = orgRepository;
        this.slugGenerator = slugGenerator;
        this.medienAssetService = medienAssetService;
    }

    public Event erstelle(UUID orgId, String name, String beschreibung, String ort,
                          LocalDate datum, LocalDate datumEnde, Integer kapazitaet) {
        Anlass anlass = new Anlass(name, datum, ort);
        validiereDatumUndKapazitaet(datum, datumEnde, kapazitaet);
        Organisation org = orgRepository.findById(orgId)
                .orElseThrow(() -> new NotFoundException("Organisation nicht gefunden: " + orgId));

        Event event = new Event();
        event.setOrg(org);
        event.setName(anlass.name());
        // findeFreienSlug verhindert hässliche 500-DB-UniqueViolation bei
        // Namens-Kollision — hängt -1, -2, … an, bis ein freier Slug gefunden ist.
        event.setSlug(slugGenerator.findeFreienSlug(
                anlass.name(), kandidat -> repository.findBySlug(kandidat).isPresent()));
        event.setBeschreibung(beschreibung);
        event.setOrt(anlass.ort());
        event.setDatum(anlass.datum());
        event.setDatumEnde(datumEnde);
        event.setKapazitaet(kapazitaet);
        return repository.save(event);
    }

    public Event aktualisiere(UUID eventId, String name, String beschreibung, String ort,
                              LocalDate datum, LocalDate datumEnde, Integer kapazitaet) {
        return aktualisiere(findeNachId(eventId).getOrg().getId(), eventId, name, beschreibung, ort,
                datum, datumEnde, kapazitaet);
    }

    public Event aktualisiere(UUID orgId, UUID eventId, String name, String beschreibung, String ort,
                              LocalDate datum, LocalDate datumEnde, Integer kapazitaet) {
        Anlass anlass = new Anlass(name, datum, ort);
        validiereDatumUndKapazitaet(datum, datumEnde, kapazitaet);
        Event event = findeNachOrgUndId(orgId, eventId);
        event.setName(anlass.name());
        // Slug bewusst NICHT mit dem geänderten Namen neu berechnen — Slugs
        // sind URL-stabil. Wer den Slug wirklich ändern will, löscht das Event
        // und legt es neu an.
        event.setBeschreibung(beschreibung);
        event.setOrt(anlass.ort());
        event.setDatum(anlass.datum());
        event.setDatumEnde(datumEnde);
        event.setKapazitaet(kapazitaet);
        return repository.save(event);
    }

    /**
     * Datum-Pflicht, End-Datum darf nicht vor Start-Datum liegen, Kapazität
     * muss positiv sein wenn gesetzt. Wirft {@link IllegalArgumentException}.
     */
    private void validiereDatumUndKapazitaet(LocalDate datum, LocalDate datumEnde, Integer kapazitaet) {
        if (datum == null) {
            throw new IllegalArgumentException("Datum ist Pflicht");
        }
        if (datumEnde != null && datumEnde.isBefore(datum)) {
            throw new IllegalArgumentException(
                    "End-Datum darf nicht vor dem Start-Datum liegen");
        }
        if (kapazitaet != null && kapazitaet <= 0) {
            throw new IllegalArgumentException("Kapazität muss eine positive Zahl sein");
        }
    }

    public void loesche(UUID eventId) {
        Event event = findeNachId(eventId);
        loesche(repository.findeUndSperreNachOrg(eventId, event.getOrg().getId())
                .orElseThrow(() -> new NotFoundException("Anlass nicht gefunden.")));
    }

    public void loesche(UUID orgId, UUID eventId) {
        loesche(repository.findeUndSperreNachOrg(eventId, orgId)
                .orElseThrow(() -> new NotFoundException("Anlass nicht gefunden.")));
    }

    public void speichereBild(UUID orgId, UUID eventId, MultipartFile datei) {
        repository.findeUndSperreNachOrg(eventId, orgId)
                .orElseThrow(() -> new NotFoundException("Anlass nicht gefunden."));
        MedienAsset neuesBild = medienAssetService.speichere(datei, EntityTyp.EVENT, eventId, AssetTyp.COVER);
        medienAssetService.findeNachEntity(EntityTyp.EVENT, eventId).stream()
                .filter(asset -> asset.getAssetTyp() == AssetTyp.COVER)
                .filter(asset -> !asset.getId().equals(neuesBild.getId()))
                .map(MedienAsset::getId)
                .forEach(medienAssetService::loesche);
    }

    public void loescheBild(UUID orgId, UUID eventId) {
        repository.findeUndSperreNachOrg(eventId, orgId)
                .orElseThrow(() -> new NotFoundException("Anlass nicht gefunden."));
        medienAssetService.loescheNachEntity(EntityTyp.EVENT, eventId);
    }

    public void loescheBilderNachOrg(UUID orgId) {
        repository.findByOrgIdOrderByDatumAsc(orgId).forEach(event ->
                medienAssetService.loescheNachEntity(EntityTyp.EVENT, event.getId()));
    }

    private void loesche(Event event) {
        medienAssetService.loescheNachEntity(EntityTyp.EVENT, event.getId());
        repository.delete(event);
    }

    @Transactional(readOnly = true)
    public Event findeNachId(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Event nicht gefunden: " + id));
    }

    @Transactional(readOnly = true)
    public Optional<UUID> findeOrgIdNachEventId(UUID eventId) {
        return repository.findById(eventId).map(event -> event.getOrg().getId());
    }

    @Transactional(readOnly = true)
    public List<Event> findeNachOrg(UUID orgId) {
        return repository.findByOrgIdOrderByDatumAsc(orgId);
    }

    /** View-Variante — Controller braucht keine Entity-Liste (ARCH-02). */
    @Transactional(readOnly = true)
    public List<EventView> findeViewsNachOrg(UUID orgId) {
        return EventView.von(findeNachOrg(orgId));
    }

    @Transactional(readOnly = true)
    public EventView findeViewNachOrgUndId(UUID orgId, UUID eventId) {
        return EventView.von(findeNachOrgUndId(orgId, eventId));
    }

    @Transactional(readOnly = true)
    private Event findeNachOrgUndId(UUID orgId, UUID eventId) {
        return repository.findByIdAndOrgId(eventId, orgId)
                .orElseThrow(() -> new NotFoundException("Anlass nicht gefunden."));
    }

    @Transactional(readOnly = true)
    public Optional<EventView> findeNaechstenViewNachOrg(UUID orgId) {
        return repository.findFirstByOrgIdAndDatumGreaterThanEqualOrderByDatumAsc(orgId, LocalDate.now())
                .map(EventView::von);
    }

    /**
     * Kommende Events fuer die angegebenen Orgs, sortiert nach Datum aufsteigend.
     * Wird vom DashboardService verwendet.
     */
    @Transactional(readOnly = true)
    public List<Event> findeKommendeNachOrgIds(Collection<UUID> orgIds, int limit) {
        if (orgIds.isEmpty()) {
            return List.of();
        }
        return repository.findByOrgIdInAndDatumGreaterThanEqualOrderByDatumAsc(orgIds, LocalDate.now())
                .stream()
                .limit(limit)
                .toList();
    }
}

