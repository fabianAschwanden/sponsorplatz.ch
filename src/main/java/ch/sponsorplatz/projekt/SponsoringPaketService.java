package ch.sponsorplatz.projekt;

import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.gegenleistung.application.GegenleistungTypView;
import ch.sponsorplatz.gegenleistung.application.GegenleistungView;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketUebersicht;
import ch.sponsorplatz.organisation.OrganisationView;
import ch.sponsorplatz.shared.exception.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class SponsoringPaketService {

    private final SponsoringPaketRepository repository;
    private final ProjektRepository projektRepository;
    private final GegenleistungPaketAnwendung gegenleistungAnwendung;

    public SponsoringPaketService(SponsoringPaketRepository repository,
                                   ProjektRepository projektRepository,
                                   GegenleistungPaketAnwendung gegenleistungAnwendung) {
        this.repository = repository;
        this.projektRepository = projektRepository;
        this.gegenleistungAnwendung = gegenleistungAnwendung;
    }

    @Transactional(readOnly = true)
    public Optional<SponsoringPaket> findeNachId(UUID paketId) {
        return repository.findById(paketId);
    }

    /**
     * Lädt Paket inkl. Projekt und Empfänger-Org — für Anfrage-Erstellungs-Form,
     * damit Template Org-Name/Projekt-Name ohne LazyInit anzeigen kann.
     */
    @Transactional(readOnly = true)
    public Optional<SponsoringPaket> findeNachIdMitProjektUndOrg(UUID paketId) {
        return repository.findByIdMitProjektUndOrg(paketId);
    }

    /**
     * Snapshot für die Anfrage-Erstellungs-Form: Paket-Stammdaten + Projekt-Kopf +
     * Empfänger-Org als View. Controller braucht keine Entity (ARCH-02).
     */
    @Transactional(readOnly = true)
    public PaketAnfrageInfo findePaketAnfrageInfo(UUID paketId) {
        SponsoringPaket paket = repository.findByIdMitProjektUndOrg(paketId)
                .orElseThrow(() -> new NotFoundException("Paket nicht gefunden: " + paketId));
        Projekt projekt = paket.getProjekt();
        GegenleistungPaketUebersicht uebersicht = gegenleistungAnwendung.uebersicht(paket.getId());
        if (!paket.isAktiv()
                || projekt.getSichtbarkeit() != Sichtbarkeit.OEFFENTLICH
                || !projekt.getOrg().getStatus().istSichtbar()
                || !uebersicht.aktivierbar()) {
            throw new NotFoundException("Paket nicht gefunden: " + paketId);
        }
        return new PaketAnfrageInfo(
                paket.getId(),
                paket.getName(),
                paket.getPreisChf(),
                paket.getBeschreibung(),
                projekt.getName(),
                projekt.getSlug(),
                OrganisationView.von(projekt.getOrg()),
                uebersicht);
    }

    /**
     * Datenpaket für die Anfrage-Erstellungs-Form — Paket + Projekt-Kopf +
     * Empfänger-Org-View ohne dass der Controller die Entity-Kette berühren muss.
     */
    public record PaketAnfrageInfo(
            UUID paketId,
            String paketName,
            BigDecimal paketPreisChf,
            String paketBeschreibung,
            String projektName,
            String projektSlug,
            OrganisationView empfaengerOrg,
            GegenleistungPaketUebersicht uebersicht) {

        public PaketAnfrageInfo(
                UUID paketId,
                String paketName,
                BigDecimal paketPreisChf,
                String projektName,
                String projektSlug,
                OrganisationView empfaengerOrg) {
            this(paketId, paketName, paketPreisChf, null, projektName, projektSlug, empfaengerOrg,
                    new GegenleistungPaketUebersicht(List.of(), 0, 0, false));
        }
    }

    @Transactional(readOnly = true)
    public List<SponsoringPaket> findeNachProjekt(UUID projektId) {
        return repository.findByProjektIdOrderBySortierungAsc(projektId);
    }

    /** View-Variante — Controller braucht keine Entity-Liste (ARCH-02). */
    @Transactional(readOnly = true)
    public List<SponsoringPaketView> findeViewsNachProjekt(UUID projektId) {
        return findeNachProjekt(projektId).stream().map(this::alsView).toList();
    }

    /** Erstellt ein Paket via Projekt-Slug statt Entity (ARCH-02). */
    public void erstelleNachProjektSlug(
            String projektSlug, String name, String beschreibung, BigDecimal preisChf,
            List<GegenleistungEingabe> gegenleistungen) {
        Projekt projekt = projektRepository.findBySlug(projektSlug)
                .orElseThrow(() -> new NotFoundException("Projekt nicht gefunden: " + projektSlug));
        erstelle(projekt, name, beschreibung, preisChf, gegenleistungen);
    }

    public void aktualisiereNachProjektSlug(
            String projektSlug, UUID paketId, String name, String beschreibung, BigDecimal preisChf,
            List<GegenleistungEingabe> gegenleistungen) {
        Projekt projekt = projektRepository.findBySlug(projektSlug)
                .orElseThrow(() -> new NotFoundException("Projekt nicht gefunden: " + projektSlug));
        SponsoringPaket paket = repository.findById(paketId)
                .filter(gefunden -> gefunden.getProjekt().getId().equals(projekt.getId()))
                .orElseThrow(() -> new NotFoundException("Paket nicht gefunden: " + paketId));
        pruefeName(name);
        aktualisiere(paket, name, beschreibung, preisChf);
        repository.save(paket);
        gegenleistungAnwendung.speichere(paket.getId(), gegenleistungen);
    }

    @Transactional(readOnly = true)
    public SponsoringPaketView findeViewNachProjektSlugUndId(String projektSlug, UUID paketId) {
        Projekt projekt = projektRepository.findBySlug(projektSlug)
                .orElseThrow(() -> new NotFoundException("Projekt nicht gefunden: " + projektSlug));
        SponsoringPaket paket = repository.findById(paketId)
                .filter(gefunden -> gefunden.getProjekt().getId().equals(projekt.getId()))
                .orElseThrow(() -> new NotFoundException("Paket nicht gefunden: " + paketId));
        return alsView(paket);
    }

    @Transactional(readOnly = true)
    public List<GegenleistungTypView> katalog() {
        return gegenleistungAnwendung.katalog();
    }

    @Transactional(readOnly = true)
    public List<SponsoringPaket> findeAktiveNachProjekt(UUID projektId) {
        return repository.findByProjektIdAndAktivTrueOrderBySortierungAsc(projektId);
    }

    /** View-Variante — Controller braucht keine Entity-Liste (ARCH-02). */
    @Transactional(readOnly = true)
    public List<SponsoringPaketView> findeAktiveViewsNachProjekt(UUID projektId) {
        return findeAktiveNachProjekt(projektId).stream().map(this::alsView).toList();
    }

    public SponsoringPaket erstelle(Projekt projekt, String name, String beschreibung, BigDecimal preisChf,
                                    List<GegenleistungEingabe> gegenleistungen) {
        pruefeName(name);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        aktualisiere(paket, name, beschreibung, preisChf);
        paket.setAktiv(true);
        SponsoringPaket gespeichert = repository.save(paket);
        gegenleistungAnwendung.speichere(gespeichert.getId(), gegenleistungen);
        return gespeichert;
    }

    public SponsoringPaket deaktiviere(UUID paketId) {
        SponsoringPaket paket = repository.findById(paketId)
                .orElseThrow(() -> new NotFoundException("Paket nicht gefunden: " + paketId));
        paket.setAktiv(false);
        return repository.save(paket);
    }

    private SponsoringPaketView alsView(SponsoringPaket paket) {
        return SponsoringPaketView.von(paket, gegenleistungAnwendung.uebersicht(paket.getId()));
    }

    public SponsoringPaketView vorschau(SponsoringPaketFormDto form) {
        GegenleistungPaketUebersicht uebersicht = gegenleistungAnwendung.vorschau(form.zuEingaben());
        return new SponsoringPaketView(
                form.getId(), form.getName(), form.getBeschreibung(), form.getPreisChf(), true,
                uebersicht.gegenleistungen(), uebersicht.aktiveAnzahl(), uebersicht.passiveAnzahl(),
                uebersicht.aktivierbar());
    }

    private static void pruefeName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Paketname darf nicht leer sein");
        }
    }

    private static void aktualisiere(SponsoringPaket paket, String name, String beschreibung, BigDecimal preisChf) {
        paket.setName(name.trim());
        paket.setBeschreibung(beschreibung);
        paket.setPreisChf(preisChf);
    }
}

