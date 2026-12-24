package ch.sponsorplatz.anfrage;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ch.sponsorplatz.aufgabe.AufgabenEngine;
import ch.sponsorplatz.anfrage.application.SponsoringVerbindungPort;
import ch.sponsorplatz.anfrage.application.VerbundenerVereinView;
import ch.sponsorplatz.benachrichtigung.BenachrichtigungTyp;
import ch.sponsorplatz.benachrichtigung.NotificationService;
import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.engagement.application.EngagementAnlegen;
import ch.sponsorplatz.engagement.application.EngagementEingabe;
import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.projekt.SponsoringPaketRepository;
import ch.sponsorplatz.projekt.SponsoringPaketService;
import ch.sponsorplatz.shared.exception.NotFoundException;
import org.springframework.security.access.AccessDeniedException;

@Service
@Transactional
public class SponsoringAnfrageService implements SponsoringVerbindungPort {

    private static final Set<AnfrageStatus> BEANTWORTET = Set.of(
            AnfrageStatus.ANGENOMMEN, AnfrageStatus.ABGELEHNT);

    private final SponsoringAnfrageRepository repository;
    private final BenachrichtigungsService benachrichtigungsService;
    private final NotificationService notificationService;
    private final MitgliedschaftRepository mitgliedschaftRepository;
    private final AppUserRepository appUserRepository;
    private final AufgabenEngine aufgabenEngine;
    private final OrganisationRepository organisationRepository;
    private final SponsoringPaketRepository sponsoringPaketRepository;
    private final SponsoringPaketService sponsoringPaketService;
    private final VertragRepository vertragRepository;
    private final EngagementAnlegen engagementAnlegen;
    private final Clock clock;

    public SponsoringAnfrageService(SponsoringAnfrageRepository repository,
            BenachrichtigungsService benachrichtigungsService,
            NotificationService notificationService,
            MitgliedschaftRepository mitgliedschaftRepository,
            AppUserRepository appUserRepository,
            AufgabenEngine aufgabenEngine,
            OrganisationRepository organisationRepository,
            SponsoringPaketRepository sponsoringPaketRepository,
            SponsoringPaketService sponsoringPaketService,
            VertragRepository vertragRepository,
            EngagementAnlegen engagementAnlegen,
            Clock clock) {
        this.repository = repository;
        this.benachrichtigungsService = benachrichtigungsService;
        this.notificationService = notificationService;
        this.mitgliedschaftRepository = mitgliedschaftRepository;
        this.appUserRepository = appUserRepository;
        this.aufgabenEngine = aufgabenEngine;
        this.organisationRepository = organisationRepository;
        this.sponsoringPaketRepository = sponsoringPaketRepository;
        this.sponsoringPaketService = sponsoringPaketService;
        this.vertragRepository = vertragRepository;
        this.engagementAnlegen = engagementAnlegen;
        this.clock = clock;
    }

    /**
     * Lookup einer Anfrage über die ID — Komfort-Methode für Controller (ARCH-01),
     * die {@link SponsoringAnfrageRepository} nicht direkt injizieren sollen.
     *
     * @throws ch.sponsorplatz.shared.exception.NotFoundException wenn die ID
     *         keiner existierenden Anfrage zugeordnet ist
     */
    @Transactional(readOnly = true)
    public SponsoringAnfrage findeNachId(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ch.sponsorplatz.shared.exception.NotFoundException(
                        "Anfrage nicht gefunden: " + id));
    }

    /** View-Variante — Controller braucht keine Entity (ARCH-02). */
    @Transactional(readOnly = true)
    public AnfrageView findeViewNachId(UUID id) {
        return AnfrageView.von(findeNachId(id));
    }

    /** View-Variante — Controller braucht keine Entity (ARCH-02). */
    @Transactional(readOnly = true)
    public List<AnfrageView> findeEingehendeViews(UUID empfaengerOrgId) {
        return AnfrageView.von(findeEingehende(empfaengerOrgId));
    }

    @Transactional(readOnly = true)
    public List<SponsoringAnfrage> findeEingehende(UUID empfaengerOrgId) {
        return repository.findByEmpfaengerOrgIdOrderByCreatedAtDesc(empfaengerOrgId);
    }

    @Transactional(readOnly = true)
    public List<SponsoringAnfrage> findeAusgehende(UUID anfragenderOrgId) {
        return repository.findByAnfragenderOrgIdOrderByCreatedAtDesc(anfragenderOrgId);
    }

    @Transactional(readOnly = true)
    public long zaehleNeue(UUID empfaengerOrgId) {
        return repository.countByEmpfaengerOrgIdAndStatus(empfaengerOrgId, AnfrageStatus.NEU);
    }

    /** Aggregat: Anzahl aller eingehenden Anfragen für mehrere Orgs (Dashboard). */
    @Transactional(readOnly = true)
    public long zaehleEingehende(Collection<UUID> empfaengerOrgIds) {
        if (empfaengerOrgIds == null || empfaengerOrgIds.isEmpty()) {
            return 0L;
        }
        return repository.countByEmpfaengerOrgIdIn(empfaengerOrgIds);
    }

    /** Aggregat: Anzahl der NEU-Anfragen für mehrere Orgs (Dashboard). */
    @Transactional(readOnly = true)
    public long zaehleNeue(Collection<UUID> empfaengerOrgIds) {
        if (empfaengerOrgIds == null || empfaengerOrgIds.isEmpty()) {
            return 0L;
        }
        return repository.countByEmpfaengerOrgIdInAndStatus(empfaengerOrgIds, AnfrageStatus.NEU);
    }

    /** View-Variante — Controller braucht keine Entity-Liste (ARCH-02). */
    @Transactional(readOnly = true)
    public List<AnfrageView> findeAlleEingehendenViews(Collection<UUID> empfaengerOrgIds) {
        return AnfrageView.von(findeAlleEingehenden(empfaengerOrgIds));
    }

    /** Alle eingehenden Anfragen über alle Orgs eines Users — für die persönliche Übersicht. */
    @Transactional(readOnly = true)
    public List<SponsoringAnfrage> findeAlleEingehenden(Collection<UUID> empfaengerOrgIds) {
        if (empfaengerOrgIds == null || empfaengerOrgIds.isEmpty()) {
            return List.of();
        }
        return repository.findByEmpfaengerOrgIdInOrderByCreatedAtDesc(empfaengerOrgIds);
    }

    /** Alle ausgehenden Anfragen über alle Orgs eines Users — für Verein→Sponsor-Übersicht. */
    @Transactional(readOnly = true)
    public List<SponsoringAnfrage> findeAlleAusgehenden(Collection<UUID> anfragenderOrgIds) {
        if (anfragenderOrgIds == null || anfragenderOrgIds.isEmpty()) {
            return List.of();
        }
        return repository.findByAnfragenderOrgIdInOrderByCreatedAtDesc(anfragenderOrgIds);
    }

    /** View-Variante von {@link #findeAusgehendeVonUser}. */
    @Transactional(readOnly = true)
    public List<AnfrageView> findeAusgehendeVonUserViews(UUID userId) {
        return AnfrageView.von(findeAusgehendeVonUser(userId));
    }

    /** View-Variante von {@link #findeAusgehendeMeinerOrgsOhneUser}. */
    @Transactional(readOnly = true)
    public List<AnfrageView> findeAusgehendeMeinerOrgsOhneUserViews(
            Collection<UUID> anfragenderOrgIds, UUID userId) {
        return AnfrageView.von(findeAusgehendeMeinerOrgsOhneUser(anfragenderOrgIds, userId));
    }

    /**
     * Bucket „Meine ausgehende Anfragen" — vom angegebenen User selbst gestellt.
     */
    @Transactional(readOnly = true)
    public List<SponsoringAnfrage> findeAusgehendeVonUser(UUID userId) {
        if (userId == null) {
            return List.of();
        }
        return repository.findByErstelltVonIdOrderByCreatedAtDesc(userId);
    }

    /**
     * Bucket „Ausgehende Anfragen meiner Organisation" — von der/den eigenen
     * Vereins-Orgs gestellt, aber <em>nicht</em> vom angegebenen User selbst.
     * Historische Anfragen (erstelltVon IS NULL) landen ebenfalls hier.
     */
    @Transactional(readOnly = true)
    public List<SponsoringAnfrage> findeAusgehendeMeinerOrgsOhneUser(
            Collection<UUID> anfragenderOrgIds, UUID userId) {
        if (anfragenderOrgIds == null || anfragenderOrgIds.isEmpty() || userId == null) {
            return List.of();
        }
        return repository.findOrgAusgehendNichtVonUser(anfragenderOrgIds, userId);
    }

    /**
     * ID-basierte Variante von {@link #erstelle} — Controller braucht keine
     * Entities anfassen (ARCH-02). Liefert direkt einen {@link AnfrageView}
     * zurück, weil der Controller den Empfänger-Org-Namen für die Flash-Meldung
     * braucht. Empfänger-Org wird vom Paket abgeleitet (Client kann sie nicht
     * manipulieren).
     */
    public AnfrageView erstelleNachIds(UUID paketId,
            UUID anfragenderOrgId,
            String nachricht,
            String kontaktName,
            String kontaktEmail,
            UUID erstelltVonUserId) {
        SponsoringPaket paket = sponsoringPaketRepository.findByIdMitProjektUndOrg(paketId)
                .orElseThrow(() -> new NotFoundException("Paket nicht gefunden: " + paketId));
        Organisation anfragenderOrg = organisationRepository.findById(anfragenderOrgId)
                .orElseThrow(() -> new NotFoundException("Org nicht gefunden: " + anfragenderOrgId));
        Organisation empfaengerOrg = paket.getProjekt().getOrg();
        return AnfrageView.von(erstelle(paket, anfragenderOrg, empfaengerOrg,
                nachricht, kontaktName, kontaktEmail, erstelltVonUserId));
    }

    /**
     * ID-basierte Variante von {@link #erstelleKontaktAnfrage} — Controller
     * braucht keine Entities (ARCH-02). Liefert {@link AnfrageView} für die
     * Flash-Meldung.
     */
    public AnfrageView erstelleKontaktAnfrageNachIds(UUID anfragenderOrgId,
            UUID empfaengerOrgId,
            String betreff,
            String nachricht,
            String kontaktName,
            String kontaktEmail,
            java.math.BigDecimal wunschBetragChf,
            UUID erstelltVonUserId) {
        Organisation anfragenderOrg = organisationRepository.findById(anfragenderOrgId)
                .orElseThrow(() -> new NotFoundException("Eigene Org nicht gefunden: " + anfragenderOrgId));
        Organisation empfaengerOrg = organisationRepository.findById(empfaengerOrgId)
                .orElseThrow(() -> new NotFoundException("Sponsor nicht gefunden: " + empfaengerOrgId));
        return AnfrageView.von(erstelleKontaktAnfrage(anfragenderOrg, empfaengerOrg,
                betreff, nachricht, kontaktName, kontaktEmail,
                wunschBetragChf, erstelltVonUserId));
    }

    public SponsoringAnfrage erstelle(SponsoringPaket paket,
            Organisation anfragenderOrg,
            Organisation empfaengerOrg,
            String nachricht,
            String kontaktName,
            String kontaktEmail,
            UUID erstelltVonUserId) {
        if (nachricht == null || nachricht.isBlank()) {
            throw new IllegalArgumentException("Nachricht darf nicht leer sein");
        }
        if (kontaktName == null || kontaktName.isBlank()) {
            throw new IllegalArgumentException("Kontaktperson darf nicht leer sein");
        }
        if (kontaktEmail == null || kontaktEmail.isBlank()) {
            throw new IllegalArgumentException("E-Mail der Kontaktperson darf nicht leer sein");
        }
        if (paket != null) {
            sponsoringPaketService.findePaketAnfrageInfo(paket.getId());
            if (repository.existsByPaketIdAndAnfragenderOrgIdAndStatus(
                    paket.getId(), anfragenderOrg.getId(), AnfrageStatus.NEU)) {
                throw new IllegalStateException("Für dieses Paket besteht bereits eine offene Anfrage.");
            }
        }
        pruefeOrganisationenSichtbar(anfragenderOrg, empfaengerOrg);

        SponsoringAnfrage anfrage = new SponsoringAnfrage();
        anfrage.setPaket(paket);
        anfrage.setAnfragenderOrg(anfragenderOrg);
        anfrage.setEmpfaengerOrg(empfaengerOrg);
        anfrage.setNachricht(nachricht.trim());
        anfrage.setKontaktName(kontaktName);
        anfrage.setKontaktEmail(kontaktEmail);
        anfrage.setStatus(AnfrageStatus.NEU);
        anfrage.setErstelltVon(ladeUser(erstelltVonUserId));
        SponsoringAnfrage gespeichert = repository.save(anfrage);

        // Benachrichtigung an Empfänger-Org (async)
        benachrichtigungsService.benachrichtigeUeberNeueAnfrage(gespeichert, kontaktEmail);

        // In-App-Notification an alle Mitglieder der Empfänger-Org
        benachrichtigeMitglieder(empfaengerOrg.getId(), BenachrichtigungTyp.NEUE_ANFRAGE,
                "Neue Sponsoring-Anfrage",
                "Von " + (kontaktName != null ? kontaktName : "Unbekannt"),
                "/organisationen/" + empfaengerOrg.getSlug() + "/anfragen");

        aufgabenEngine.onStatusWechsel(ch.sponsorplatz.aufgabe.TriggerEntityTyp.ANFRAGE, gespeichert.getId(), gespeichert.getStatus().name(), ch.sponsorplatz.aufgabe.AssigneeKontext.ausAnfrageOrgs(gespeichert.getEmpfaengerOrg(), gespeichert.getAnfragenderOrg()));
        return gespeichert;
    }

    /**
     * Erstellt eine Kontakt-Anfrage (Verein → Sponsor) ohne Paket-Bindung.
     * Betreff + Nachricht sind Pflicht; das Paket bleibt {@code null}.
     */
    public SponsoringAnfrage erstelleKontaktAnfrage(Organisation anfragenderOrg,
            Organisation empfaengerOrg,
            String betreff,
            String nachricht,
            String kontaktName,
            String kontaktEmail,
            java.math.BigDecimal wunschBetragChf,
            UUID erstelltVonUserId) {
        if (betreff == null || betreff.isBlank()) {
            throw new IllegalArgumentException("Betreff darf nicht leer sein");
        }
        if (nachricht == null || nachricht.isBlank()) {
            throw new IllegalArgumentException("Nachricht darf nicht leer sein");
        }
        if (anfragenderOrg.getId().equals(empfaengerOrg.getId())) {
            throw new IllegalArgumentException("Eigene Org kann nicht angefragt werden");
        }
        if (wunschBetragChf != null && wunschBetragChf.signum() < 0) {
            // Defense-in-depth — DB-CHECK gibt's auch, aber hier mit klarer Fehlermeldung
            throw new IllegalArgumentException("Wunsch-Betrag darf nicht negativ sein");
        }
        pruefeOrganisationenSichtbar(anfragenderOrg, empfaengerOrg);
        if (anfragenderOrg.getTyp() != OrgTyp.VEREIN || empfaengerOrg.getTyp() != OrgTyp.UNTERNEHMEN) {
            throw new AccessDeniedException("Kontakt-Anfragen sind nur von Vereinen an Sponsoren möglich.");
        }
        if (!istVerbunden(anfragenderOrg.getId(), empfaengerOrg.getId())) {
            throw new AccessDeniedException("Kontakt-Anfragen sind nur an verbundene Sponsoren möglich.");
        }

        SponsoringAnfrage anfrage = new SponsoringAnfrage();
        anfrage.setAnfragenderOrg(anfragenderOrg);
        anfrage.setEmpfaengerOrg(empfaengerOrg);
        anfrage.setBetreff(betreff.trim());
        anfrage.setNachricht(nachricht.trim());
        anfrage.setKontaktName(kontaktName);
        anfrage.setKontaktEmail(kontaktEmail);
        anfrage.setWunschBetragChf(wunschBetragChf);
        anfrage.setStatus(AnfrageStatus.NEU);
        anfrage.setErstelltVon(ladeUser(erstelltVonUserId));
        SponsoringAnfrage gespeichert = repository.save(anfrage);

        // Benachrichtigung an Empfänger-Org
        benachrichtigungsService.benachrichtigeUeberNeueAnfrage(gespeichert, kontaktEmail);

        benachrichtigeMitglieder(empfaengerOrg.getId(), BenachrichtigungTyp.NEUE_ANFRAGE,
                "Neue Kontakt-Anfrage",
                "Von " + anfragenderOrg.getName() + ": " + betreff.trim(),
                "/anfragen");

        aufgabenEngine.onStatusWechsel(ch.sponsorplatz.aufgabe.TriggerEntityTyp.ANFRAGE, gespeichert.getId(), gespeichert.getStatus().name(), ch.sponsorplatz.aufgabe.AssigneeKontext.ausAnfrageOrgs(gespeichert.getEmpfaengerOrg(), gespeichert.getAnfragenderOrg()));
        return gespeichert;
    }

    /**
     * Verbindungen zwischen Verein und Sponsor sind angenommene Anfragen oder
     * Verträge im Entwurf bzw. unterzeichnete Verträge.
     */
    @Transactional(readOnly = true)
    @Override
    public Set<UUID> findeVerbundeneSponsoren(UUID vereinId) {
        if (vereinId == null) {
            return Set.of();
        }
        Set<UUID> sponsorIds = new HashSet<>(repository.findeVerbundeneSponsorIds(
                vereinId, AnfrageStatus.ANGENOMMEN, OrgTyp.UNTERNEHMEN));
        sponsorIds.addAll(vertragRepository.findeVerbundeneSponsorIds(
                vereinId, List.of(VertragsStatus.ENTWURF, VertragsStatus.UNTERZEICHNET)));
        return Set.copyOf(sponsorIds);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean istVerbunden(UUID vereinId, UUID sponsorId) {
        if (vereinId == null || sponsorId == null) {
            return false;
        }
        return organisationRepository.findById(vereinId)
                .filter(verein -> verein.getTyp() == OrgTyp.VEREIN)
                .filter(verein -> verein.getStatus().istSichtbar())
                .isPresent()
                && findeVerbundeneSponsoren(vereinId).contains(sponsorId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VerbundenerVereinView> findeVerbundeneVereine(UUID sponsorId) {
        if (sponsorId == null) {
            return List.of();
        }
        Set<UUID> vereinIds = new HashSet<>(repository.findeVerbundeneVereinIds(
                sponsorId, AnfrageStatus.ANGENOMMEN, OrgTyp.VEREIN));
        vereinIds.addAll(vertragRepository.findeVerbundeneVereinIds(
                sponsorId, List.of(VertragsStatus.ENTWURF, VertragsStatus.UNTERZEICHNET), OrgTyp.VEREIN));
        if (vereinIds.isEmpty()) {
            return List.of();
        }
        return organisationRepository.findByIdInAndTypAndStatusInOrderByNameAsc(
                        vereinIds, OrgTyp.VEREIN, OrgStatus.SICHTBAR)
                .stream()
                .map(verein -> new VerbundenerVereinView(
                        verein.getId(), verein.getName(), verein.getSlug()))
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean hatOffenePaketAnfrage(UUID paketId, UUID sponsorId) {
        return repository.existsByPaketIdAndAnfragenderOrgIdAndStatus(
                paketId, sponsorId, AnfrageStatus.NEU);
    }

    public SponsoringAnfrage annehme(UUID anfrageId, String antwort) {
        SponsoringAnfrage anfrage = laden(anfrageId);
        pruefeNichtBeantwortet(anfrage);

        anfrage.setStatus(AnfrageStatus.ANGENOMMEN);
        anfrage.setAntwort(antwort);
        anfrage.setBeantwortetAm(Instant.now());
        SponsoringAnfrage gespeichert = repository.save(anfrage);
        erstelleEngagementWennPaketAnfrage(gespeichert);

        benachrichtigungsService.benachrichtigeUeberAntwort(gespeichert, anfrage.getKontaktEmail());

        // In-App-Notification an anfragende Org
        benachrichtigeMitglieder(anfrage.getAnfragenderOrg().getId(), BenachrichtigungTyp.ANFRAGE_ANGENOMMEN,
                "Anfrage angenommen",
                "Ihre Anfrage wurde angenommen",
                "/organisationen/" + anfrage.getAnfragenderOrg().getSlug() + "/anfragen");

        aufgabenEngine.onStatusWechsel(ch.sponsorplatz.aufgabe.TriggerEntityTyp.ANFRAGE, gespeichert.getId(), gespeichert.getStatus().name(), ch.sponsorplatz.aufgabe.AssigneeKontext.ausAnfrageOrgs(gespeichert.getEmpfaengerOrg(), gespeichert.getAnfragenderOrg()));
        return gespeichert;
    }

    private void erstelleEngagementWennPaketAnfrage(SponsoringAnfrage anfrage) {
        if (anfrage.getPaket() == null) {
            return;
        }

        Organisation anfragender = anfrage.getAnfragenderOrg();
        Organisation empfaenger = anfrage.getEmpfaengerOrg();
        boolean empfaengerIstVerein = empfaenger.getTyp() == OrgTyp.VEREIN;
        boolean anfragenderIstVerein = anfragender.getTyp() == OrgTyp.VEREIN;
        if (empfaengerIstVerein == anfragenderIstVerein) {
            return;
        }

        var projekt = anfrage.getPaket().getProjekt();
        engagementAnlegen.anlegen(new EngagementEingabe(
                anfrage.getId(),
                empfaengerIstVerein ? empfaenger.getId() : anfragender.getId(),
                empfaengerIstVerein ? anfragender.getId() : empfaenger.getId(),
                anfrage.getPaket().getId(),
                projekt.getStartDatum(),
                projekt.getEndDatum(),
                anfrage.getPaket().getPreisChf() != null
                        ? anfrage.getPaket().getPreisChf()
                        : anfrage.getWunschBetragChf()));
    }

    public SponsoringAnfrage lehneAb(UUID anfrageId, String antwort) {
        SponsoringAnfrage anfrage = laden(anfrageId);
        pruefeNichtBeantwortet(anfrage);

        anfrage.setStatus(AnfrageStatus.ABGELEHNT);
        anfrage.setAntwort(antwort);
        anfrage.setBeantwortetAm(Instant.now(clock));
        SponsoringAnfrage gespeichert = repository.save(anfrage);

        benachrichtigungsService.benachrichtigeUeberAntwort(gespeichert, anfrage.getKontaktEmail());

        // In-App-Notification an anfragende Org
        benachrichtigeMitglieder(anfrage.getAnfragenderOrg().getId(), BenachrichtigungTyp.ANFRAGE_ABGELEHNT,
                "Anfrage abgelehnt",
                "Ihre Anfrage wurde leider abgelehnt",
                "/organisationen/" + anfrage.getAnfragenderOrg().getSlug() + "/anfragen");

        aufgabenEngine.onStatusWechsel(ch.sponsorplatz.aufgabe.TriggerEntityTyp.ANFRAGE, gespeichert.getId(), gespeichert.getStatus().name(), ch.sponsorplatz.aufgabe.AssigneeKontext.ausAnfrageOrgs(gespeichert.getEmpfaengerOrg(), gespeichert.getAnfragenderOrg()));
        return gespeichert;
    }

    private void benachrichtigeMitglieder(UUID orgId, BenachrichtigungTyp typ,
            String titel, String text, String link) {
        mitgliedschaftRepository.findByOrgId(orgId)
                .forEach(m -> notificationService.benachrichtige(m.getUser().getId(), typ, titel, text, link));
    }

    /**
     * Liefert die Empfänger-Org-ID einer Anfrage — wird vom MeineAnfragenController
     * für den Authorization-Check benutzt, ohne dass der Controller die ganze
     * Anfrage laden muss.
     */
    @Transactional(readOnly = true)
    public UUID findeEmpfaengerOrgId(UUID anfrageId) {
        return repository.findById(anfrageId)
                .map(a -> a.getEmpfaengerOrg().getId())
                .orElseThrow(() -> new IllegalArgumentException("Anfrage nicht gefunden: " + anfrageId));
    }

    private SponsoringAnfrage laden(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Anfrage nicht gefunden: " + id));
    }

    /**
     * Lädt den User, der die Anfrage stellt. Bewusst defensiv: {@code null}
     * (etwa weil der Controller kein Auth-Kontext hatte) → wir akzeptieren
     * NULL erstelltVon. Eine unbekannte UUID ist dagegen ein Programmfehler,
     * darum {@link IllegalArgumentException}.
     */
    private AppUser ladeUser(UUID userId) {
        if (userId == null) {
            return null;
        }
        return appUserRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Erstellender User nicht gefunden: " + userId));
    }

    private void pruefeNichtBeantwortet(SponsoringAnfrage anfrage) {
        if (BEANTWORTET.contains(anfrage.getStatus())) {
            throw new IllegalStateException("Anfrage wurde bereits beantwortet (Status: " + anfrage.getStatus() + ")");
        }
    }

    private void pruefeOrganisationenSichtbar(Organisation anfragenderOrg, Organisation empfaengerOrg) {
        if (!istGeprueft(anfragenderOrg) || !istGeprueft(empfaengerOrg)) {
            throw new NotFoundException("Organisation nicht gefunden");
        }
    }

    private boolean istGeprueft(Organisation organisation) {
        return organisation != null && organisation.getStatus() != null
                && organisation.getStatus().istSichtbar();
    }
}
