package ch.sponsorplatz.seed;

import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.anfrage.AnfrageStatus;
import ch.sponsorplatz.anfrage.SponsoringAnfrage;
import ch.sponsorplatz.anfrage.SponsoringAnfrageRepository;
import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.engagement.application.EngagementAnlegen;
import ch.sponsorplatz.engagement.application.EngagementBeispielVeroeffentlichen;
import ch.sponsorplatz.engagement.application.EngagementEingabe;
import ch.sponsorplatz.organisation.*;
import ch.sponsorplatz.organisation.VereinsSportart;
import ch.sponsorplatz.projekt.*;
import ch.sponsorplatz.region.application.RegionVerwaltung;
import ch.sponsorplatz.region.application.RegionView;
import ch.sponsorplatz.region.domain.Stufe;
import ch.sponsorplatz.sponsorart.application.SponsorArtAnwendung;
import ch.sponsorplatz.sponsorart.domain.SponsorArt;
import ch.sponsorplatz.sponsorart.domain.MarkenProgramm;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteAblage;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteDaten;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteService;
import ch.sponsorplatz.vorteilsseite.domain.Kurzlink;
import ch.sponsorplatz.vorteilsseite.domain.Vorteil;
import ch.sponsorplatz.vorteilsseite.domain.VorteilArt;
import ch.sponsorplatz.vorteilsseite.domain.VorteilZielgruppe;
import ch.sponsorplatz.vorteilsseite.domain.Vorteilsseite;
import ch.sponsorplatz.vorteilsseite.domain.VorteilsseiteStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Erstellt Beispiel-Daten im Profil "demo" für Stakeholder-Präsentationen
 * und Validierungs-Interviews.
 *
 * <p>Idempotent: Bereits vorhandene Demo-Daten werden übersprungen; fehlende Bilder werden ergänzt.
 * Aktivierung: {@code spring.profiles.active=demo} oder {@code --spring.profiles.active=demo}.
 */
@Component
@Profile("demo")
public class DemoSeedRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoSeedRunner.class);
    private static final String IDEMPOTENZ_SLUG = "fc-beispiel-zuerich";
    private static final String MUSTERDORF_SLUG = "turnverein-musterdorf";
    private static final String MUSTER_AGENTUR_SLUG = "muster-agentur";
    private static final String MUSTERDORF_PROJEKT_SLUG = "turnfest-musterdorf";
    private static final String MUSTERDORF_EVENT_SLUG = "turnfest-musterdorf";
    private static final Map<String, DemoVereinsprofil> DEMO_VEREINSPROFILE = Map.of(
            "fc-beispiel-zuerich", new DemoVereinsprofil(VereinsSportart.BALLSPORT, 200, "8001", "Zürich"),
            "rehafit-bern", new DemoVereinsprofil(VereinsSportart.GESUNDHEIT_PRAEVENTION, 120, "3000", "Bern"),
            "mindbalance-luzern",
            new DemoVereinsprofil(VereinsSportart.GESUNDHEIT_PRAEVENTION, 80, "6000", "Luzern"),
            "vitafresh-basel",
            new DemoVereinsprofil(VereinsSportart.GESUNDHEIT_PRAEVENTION, 60, "4000", "Basel"),
            "selbsthilfe-aargau",
            new DemoVereinsprofil(VereinsSportart.GESUNDHEIT_PRAEVENTION, 90, "5000", "Aarau"),
            "turnverein-musterdorf",
            new DemoVereinsprofil(VereinsSportart.TURNEN_GYMNASTIK, 150, "5000", "Aarau"));
    private static final List<String> DEMO_ORGANISATIONS_SLUGS = List.of(
            "fc-beispiel-zuerich", "rehafit-bern", "mindbalance-luzern", "vitafresh-basel",
            "selbsthilfe-aargau", "turnverein-musterdorf", "muster-versicherung", "apotheke-am-platz", "bio-muster-foods",
            "beispielmarke", "toppharm-apotheken", "biosuisse-foods");
    static final List<DemoOrganisationUmbenennung> DEMO_ORGANISATIONS_UMBENENNUNGEN = List.of(
            new DemoOrganisationUmbenennung("toppharm-apotheken", "Apotheke am Platz", "apotheke-am-platz"),
            new DemoOrganisationUmbenennung("biosuisse-foods", "Bio Muster Foods", "bio-muster-foods")
    );
    private static final List<String> PROJEKT_BILDER = List.of(
            "sommerfest-2026",
            "junioren-camp-2026",
            "aqua-reha-programm",
            "bewegungstag-fuer-alle",
            "achtsamkeits-retreat",
            "resilienz-kurs-herbst",
            "kochkurs-herbst-winter",
            "schulprojekt-gesund-essen",
            "peer-beratungs-netzwerk",
            "jahrestagung-selbsthilfe"
    );
    private static final List<String> ORGANISATIONS_BILDER = List.of(
            "fc-beispiel-zuerich",
            "rehafit-bern",
            "mindbalance-luzern",
            "vitafresh-basel",
            "selbsthilfe-aargau",
            "muster-versicherung",
            "apotheke-am-platz",
            "bio-muster-foods",
            MUSTERDORF_SLUG,
            "beispielmarke",
            MUSTER_AGENTUR_SLUG
    );

    private final AppUserRepository userRepository;
    private final OrganisationRepository orgRepository;
    private final MitgliedschaftRepository mitgliedschaftRepository;
    private final ProjektRepository projektRepository;
    private final SponsoringPaketRepository paketRepository;
    private final SponsoringAnfrageRepository anfrageRepository;
    private final GegenleistungPaketAnwendung gegenleistungAnwendung;
    private final MedienAssetService medienAssetService;
    private final PasswordEncoder encoder;
    private final SponsorArtAnwendung sponsorArtAnwendung;
    private final EventRepository eventRepository;
    private final VorteilsseiteAblage vorteilsseiteAblage;
    private final EngagementAnlegen engagementAnlegen;
    private final EngagementBeispielVeroeffentlichen engagementBeispielVeroeffentlichen;
    private final RegionVerwaltung regionVerwaltung;

    public DemoSeedRunner(AppUserRepository userRepository,
                          OrganisationRepository orgRepository,
                          MitgliedschaftRepository mitgliedschaftRepository,
                          ProjektRepository projektRepository,
                          SponsoringPaketRepository paketRepository,
                          SponsoringAnfrageRepository anfrageRepository,
                          GegenleistungPaketAnwendung gegenleistungAnwendung,
                          MedienAssetService medienAssetService,
                          PasswordEncoder encoder,
                          SponsorArtAnwendung sponsorArtAnwendung,
                          EventRepository eventRepository,
                          VorteilsseiteAblage vorteilsseiteAblage,
                          EngagementAnlegen engagementAnlegen,
                          EngagementBeispielVeroeffentlichen engagementBeispielVeroeffentlichen,
                          RegionVerwaltung regionVerwaltung) {
        this.userRepository = userRepository;
        this.orgRepository = orgRepository;
        this.mitgliedschaftRepository = mitgliedschaftRepository;
        this.projektRepository = projektRepository;
        this.paketRepository = paketRepository;
        this.anfrageRepository = anfrageRepository;
        this.gegenleistungAnwendung = gegenleistungAnwendung;
        this.medienAssetService = medienAssetService;
        this.encoder = encoder;
        this.sponsorArtAnwendung = sponsorArtAnwendung;
        this.eventRepository = eventRepository;
        this.vorteilsseiteAblage = vorteilsseiteAblage;
        this.engagementAnlegen = engagementAnlegen;
        this.engagementBeispielVeroeffentlichen = engagementBeispielVeroeffentlichen;
        this.regionVerwaltung = regionVerwaltung;
    }

    @Override
    public void run(String... args) {
        if (orgRepository.findBySlug(IDEMPOTENZ_SLUG).isEmpty()) {
            erstelleDemoDaten();
        } else {
            log.info("DEMO-Seed: Daten existieren bereits (Slug {} vorhanden) — übersprungen.", IDEMPOTENZ_SLUG);
        }

        markiereBekannteDemoOrganisationen();
        ergaenzeDemoRegionsfreigabe();
        benenneDemoOrganisationenUm();
        erstelleDemoSponsorArten();
        erstelleDemoVorteilsseite();
        ergaenzeFehlendeDemoGegenleistungen();
        erstelleBeispielEngagement();
        erstelleDemoBilder();
    }

    private void erstelleBeispielEngagement() {
        Organisation verein = orgRepository.findBySlug(MUSTERDORF_SLUG).orElse(null);
        Organisation sponsor = orgRepository.findBySlug("beispielmarke").orElse(null);
        Projekt projekt = projektRepository.findBySlug(MUSTERDORF_PROJEKT_SLUG).orElse(null);
        if (verein == null || sponsor == null || projekt == null
                || !verein.isBeispiel() || !sponsor.isBeispiel()) {
            return;
        }

        SponsoringPaket paket = paketRepository.findByProjektIdOrderBySortierungAsc(projekt.getId()).stream()
                .filter(paketKandidat -> paketKandidat.getName().equals("Gemeinsam bewegen"))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Demo-Paket für das Beispiel-Engagement fehlt."));
        SponsoringAnfrage anfrage = anfrageRepository
                .findByAnfragenderOrgIdAndStatusOrderByCreatedAtDesc(
                        sponsor.getId(), AnfrageStatus.ANGENOMMEN, List.of(OrgStatus.VERIFIED, OrgStatus.ACTIVE))
                .stream()
                .filter(kandidat -> kandidat.getEmpfaengerOrg().getId().equals(verein.getId()))
                .filter(kandidat -> kandidat.getPaket() != null
                        && kandidat.getPaket().getId().equals(paket.getId()))
                .findFirst()
                .orElseGet(() -> erstelleBeispielAnfrage(paket, sponsor, verein));

        UUID engagementId = engagementAnlegen.anlegen(new EngagementEingabe(
                anfrage.getId(), verein.getId(), sponsor.getId(), paket.getId(),
                projekt.getStartDatum(), projekt.getEndDatum(), paket.getPreisChf()));
        engagementBeispielVeroeffentlichen.veroeffentlicheWennBeispiel(engagementId);
    }

    private SponsoringAnfrage erstelleBeispielAnfrage(
            SponsoringPaket paket, Organisation sponsor, Organisation verein) {
        SponsoringAnfrage anfrage = new SponsoringAnfrage();
        anfrage.setPaket(paket);
        anfrage.setAnfragenderOrg(sponsor);
        anfrage.setEmpfaengerOrg(verein);
        anfrage.setStatus(AnfrageStatus.ANGENOMMEN);
        anfrage.setNachricht("Beispiel-Anfrage für eine fiktive Partnerschaft.");
        anfrage.setAntwort("Beispiel-Zusage.");
        anfrage.setBeantwortetAm(Instant.now());
        return anfrageRepository.save(anfrage);
    }

    private void ergaenzeDemoRegionsfreigabe() {
        AppUser demoAdmin = userRepository.findByEmail("demo@sponsorplatz.ch").orElse(null);
        if (demoAdmin == null) {
            log.warn("DEMO-Regionsfreigabe übersprungen: Demo-Verwaltung fehlt.");
            return;
        }
        RegionView pilot = regionVerwaltung.alleRegionen(demoAdmin.getId()).stream()
                .filter(region -> region.code().equals("pilot"))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Die Pilotregion für die Demo-Suche fehlt."));
        if (!pilot.freigeschalteteStufen().contains(Stufe.FINDEN_UND_ZUSAGEN)) {
            regionVerwaltung.schalteStufe(
                    pilot.id(), Stufe.FINDEN_UND_ZUSAGEN, true, demoAdmin.getId());
        }
    }

    private void erstelleDemoSponsorArten() {
        AppUser demoAdmin = userRepository.findByEmail("demo@sponsorplatz.ch").orElse(null);
        if (demoAdmin == null) {
            log.warn("DEMO-Sponsorprofile übersprungen: Demo-Verwaltung fehlt.");
            return;
        }
        Organisation marke = orgRepository.findBySlug("beispielmarke")
                .orElseGet(() -> erstelleSponsor("Beispielmarke", "beispielmarke", SponsorBranche.ANDERE,
                        "Neutrale Beispielmarke mit Programmen für den Demo-Betrieb."));
        markiereAlsBeispiel(marke);
        erstelleMitgliedschaftWennFehlt(demoAdmin, marke);
        sponsorArtAnwendung.speichereProfil(
                marke.getSlug(), SponsorArt.MARKE, null, java.util.Set.of(), demoAdmin.getId());
        sponsorArtAnwendung.setzePilotZugang(marke.getId(), true, demoAdmin.getId());

        var programme = sponsorArtAnwendung.programme(marke.getSlug(), demoAdmin.getId());
        if (programme.stream().noneMatch(p -> p.name().equals("Beispielprogramm Eins"))) {
            sponsorArtAnwendung.legeProgrammAn(
                    marke.getSlug(), "Beispielprogramm Eins", "Neutrales Beispielprogramm.", demoAdmin.getId());
        }
        if (programme.stream().noneMatch(p -> p.name().equals("Beispielprogramm Zwei"))) {
            sponsorArtAnwendung.legeProgrammAn(
                    marke.getSlug(), "Beispielprogramm Zwei", "Weiteres neutrales Beispielprogramm.", demoAdmin.getId());
        }

        List<UUID> programmIds = sponsorArtAnwendung.programme(marke.getSlug(), demoAdmin.getId()).stream()
                .filter(MarkenProgramm::aktiv)
                .map(MarkenProgramm::id)
                .toList();
        if (programmIds.size() < 2) {
            throw new IllegalStateException("Die Demo-Marke braucht zwei aktive Programme.");
        }

        Organisation agentur = orgRepository.findBySlug("muster-versicherung")
                .orElseThrow(() -> new IllegalStateException("Demo-Agentur fehlt."));
        Organisation lokalerPartner = orgRepository.findBySlug("apotheke-am-platz")
                .orElseThrow(() -> new IllegalStateException("Demo-Partner fehlt."));
        Optional<Organisation> musterAgentur = orgRepository.findBySlug(MUSTER_AGENTUR_SLUG);
        if (musterAgentur.isEmpty()) {
            musterAgentur = Optional.of(erstelleSponsor(
                    "Muster Agentur", MUSTER_AGENTUR_SLUG, SponsorBranche.ANDERE,
                    "Fiktive Agentur für Beispielprojekte."));
        }
        List<ch.sponsorplatz.sponsorart.application.SponsorRegionPort.RegionDaten> regionen =
                sponsorArtAnwendung.regionen();
        if (regionen.isEmpty()) {
            throw new IllegalStateException("Für das Demo-Marktgebiet fehlt eine Region.");
        }
        sponsorArtAnwendung.speichereProfil(
                agentur.getSlug(), SponsorArt.AGENTUR, marke.getId(),
                java.util.Set.of(regionen.getFirst().id()), demoAdmin.getId());
        sponsorArtAnwendung.speichereProfil(
                lokalerPartner.getSlug(), SponsorArt.LOKALER_PARTNER, null,
                java.util.Set.of(), demoAdmin.getId());
        sponsorArtAnwendung.speichereTeilnahmen(
                agentur.getSlug(), java.util.Set.copyOf(programmIds), demoAdmin.getId());
        sponsorArtAnwendung.speichereTeilnahmen(
                lokalerPartner.getSlug(), java.util.Set.copyOf(programmIds), demoAdmin.getId());
        musterAgentur.filter(Organisation::isBeispiel).ifPresent(organisation -> {
            sponsorArtAnwendung.speichereProfil(
                    organisation.getSlug(), SponsorArt.AGENTUR, marke.getId(),
                    java.util.Set.of(regionen.getFirst().id()), demoAdmin.getId());
            sponsorArtAnwendung.speichereTeilnahmen(
                    organisation.getSlug(), java.util.Set.copyOf(programmIds), demoAdmin.getId());
            erstelleMitgliedschaftWennFehlt(demoAdmin, organisation);
        });
    }

    private void markiereBekannteDemoOrganisationen() {
        for (String slug : DEMO_ORGANISATIONS_SLUGS) {
            orgRepository.findBySlug(slug).ifPresent(organisation -> {
                markiereAlsBeispiel(organisation);
                ergaenzeDemoVereinsprofil(organisation);
            });
        }
    }

    private void ergaenzeDemoVereinsprofil(Organisation organisation) {
        DemoVereinsprofil profil = DEMO_VEREINSPROFILE.get(organisation.getSlug());
        if (!organisation.isBeispiel() || profil == null || organisation.getTyp() != OrgTyp.VEREIN) {
            return;
        }
        boolean geaendert = false;
        if (organisation.getSportart() == null) {
            organisation.setSportart(profil.sportart());
            geaendert = true;
        }
        if (organisation.getMitgliederzahl() == null) {
            organisation.setMitgliederzahl(profil.mitgliederzahl());
            geaendert = true;
        }
        if (organisation.getPostleitzahl() == null) {
            organisation.setPostleitzahl(profil.plz());
            geaendert = true;
        }
        if (organisation.getOrt() == null) {
            organisation.setOrt(profil.ort());
            geaendert = true;
        }
        if (geaendert) {
            orgRepository.save(organisation);
        }
    }

    private void markiereAlsBeispiel(Organisation organisation) {
        if (!organisation.isBeispiel()) {
            organisation.setBeispiel(true);
            orgRepository.save(organisation);
        }
    }

    private void erstelleDemoVorteilsseite() {
        AppUser demoAdmin = userRepository.findByEmail("demo@sponsorplatz.ch").orElse(null);
        if (demoAdmin == null) {
            log.warn("DEMO-Vorteilsseite übersprungen: Demo-Verwaltung fehlt.");
            return;
        }
        Optional<Organisation> vorhandenerVerein = orgRepository.findBySlug(MUSTERDORF_SLUG);
        if (vorhandenerVerein.isPresent() && !vorhandenerVerein.get().isBeispiel()) {
            log.warn("DEMO-Vorteilsseite übersprungen: Der vorgesehene Verein ist nicht als Beispiel markiert.");
            return;
        }
        Organisation verein = vorhandenerVerein.orElseGet(() -> erstelleVerein(
                "Turnverein Musterdorf", MUSTERDORF_SLUG, Branche.SPORT,
                "Fiktiver Verein für Turnen und gemeinschaftliche Bewegung."));
        ergaenzeDemoVereinsprofil(verein);
        Optional<Organisation> partner = orgRepository.findBySlug(MUSTER_AGENTUR_SLUG)
                .filter(Organisation::isBeispiel);
        if (partner.isEmpty()) {
            log.warn("DEMO-Vorteilsseite übersprungen: Die Beispiel-Agentur fehlt.");
            return;
        }
        Optional<VorteilsseiteDaten> belegterKurzlink =
                vorteilsseiteAblage.findeNachKurzlink(VorteilsseiteService.BEISPIEL_KURZLINK);
        if (belegterKurzlink
                .filter(daten -> daten.seite().vereinId().equals(verein.getId()))
                .isPresent()) {
            return;
        }
        if (belegterKurzlink.isPresent()) {
            log.warn("DEMO-Vorteilsseite übersprungen: Der vorgesehene Kurzlink ist bereits belegt.");
            return;
        }

        erstelleMitgliedschaftWennFehlt(demoAdmin, verein);
        Optional<Projekt> projekt = erstelleMusterDorfProjekt(verein);
        if (projekt.isEmpty() || !erstelleMusterDorfEvent(verein)) {
            return;
        }
        erstelleMusterDorfVerbindung(partner.get(), verein, projekt.get());
        Instant freigabe = Instant.now();
        UUID seiteId = UUID.randomUUID();
        List<Vorteil> vorteile = beispielVorteile(seiteId);
        Vorteilsseite entwurf = new Vorteilsseite(
                seiteId, verein.getId(), partner.get().getId(),
                new Kurzlink(VorteilsseiteService.BEISPIEL_KURZLINK), false,
                VorteilsseiteStatus.ENTWURF, null, null,
                "Wähle einen Vorteil aus und lies die Hinweise dazu.\n"
                        + "Melde dich bei der im Vorteil genannten Stelle.\n"
                        + "Zeige bei Bedarf die Informationen auf dieser Seite vor.",
                vorteile);
        Vorteilsseite freigegeben = entwurf.erteileFreigabe(true, freigabe).erteileFreigabe(false, freigabe);
        vorteilsseiteAblage.speichere(freigegeben);
    }

    private List<Vorteil> beispielVorteile(UUID seiteId) {
        return List.of(
                vorteil(seiteId, VorteilArt.RAHMENVERTRAG, "Gemeinsam in Bewegung",
                        "Ein Rahmen für gemeinsame Angebote rund um Bewegung im Vereinsalltag.",
                        VorteilZielgruppe.ALLE, "Frage nach den aktuellen Möglichkeiten.",
                        "Die Informationen gelten für alle Vereinsmitglieder."),
                vorteil(seiteId, VorteilArt.GUTHABEN_BEITRAG, "Unterstützung für den Vereinsbeitrag",
                        "Ein Beispielangebot, das den Zugang zum Verein erleichtern kann.",
                        VorteilZielgruppe.VERSICHERTE, "Lies die Teilnahmehinweise vor der Anfrage.",
                        "Erkundige dich beim Verein nach weiteren Möglichkeiten."),
                vorteil(seiteId, VorteilArt.PARTNERBETRIEBE, "Angebote bei Partnerbetrieben",
                        "Entdecke Angebote bei den Partnerbetrieben des Vereins.",
                        VorteilZielgruppe.ALLE, "Nenne bei der Kontaktaufnahme den Verein.",
                        "Frage den Betrieb direkt nach dem Angebot."),
                vorteil(seiteId, VorteilArt.AKTION, "Gemeinsam aktiv",
                        "Der Verein lädt zu gemeinsamen Bewegungsangeboten ein.",
                        VorteilZielgruppe.ALLE, "Melde dich über die im Verein genannten Wege an.",
                        "Die Aktion steht auch ohne Partnerstatus offen."),
                vorteil(seiteId, VorteilArt.ANLASS, "Begegnung am Turnfest",
                        "Lerne den Verein und seine Angebote am Turnfest kennen.",
                        VorteilZielgruppe.ALLE, "Informiere dich beim Verein über die Teilnahme.",
                        "Besuche den Anlass und komm mit dem Verein ins Gespräch."));
    }

    private Vorteil vorteil(
            UUID seiteId, VorteilArt art, String titel, String kurztext, VorteilZielgruppe zielgruppe,
            String hinweisPartnerin, String hinweisAnderswo) {
        return new Vorteil(UUID.randomUUID(), seiteId, art, titel, kurztext, zielgruppe,
                hinweisPartnerin, hinweisAnderswo, null, art.ordinal());
    }

    private Optional<Projekt> erstelleMusterDorfProjekt(Organisation verein) {
        Optional<Projekt> vorhandenesProjekt = projektRepository.findBySlug(MUSTERDORF_PROJEKT_SLUG);
        if (vorhandenesProjekt.isPresent()
                && !vorhandenesProjekt.get().getOrg().getId().equals(verein.getId())) {
            log.warn("DEMO-Projekt übersprungen: Der vorgesehene Projekt-Slug gehört nicht zum Beispielverein.");
            return Optional.empty();
        }
        Projekt projekt = vorhandenesProjekt.orElseGet(() -> erstelleProjekt(
                        verein, "Turnfest im Musterdorf", MUSTERDORF_PROJEKT_SLUG, "Turnen",
                        "Musterdorf", "Ein fiktiver Anlass für Bewegung und Begegnung im Verein.",
                        LocalDate.now().plusMonths(3), LocalDate.now().plusMonths(3).plusDays(1)));
        List<SponsoringPaket> vorhandenePakete =
                paketRepository.findByProjektIdOrderBySortierungAsc(projekt.getId());
        if (vorhandenePakete.stream().noneMatch(paket -> paket.getName().equals("Begegnung ermöglichen"))) {
            erstelleDemoPaket(projekt, "Begegnung ermöglichen", 0);
        }
        if (vorhandenePakete.stream().noneMatch(paket -> paket.getName().equals("Gemeinsam bewegen"))) {
            erstelleDemoPaket(projekt, "Gemeinsam bewegen", 1);
        }
        return Optional.of(projekt);
    }

    private void erstelleDemoPaket(Projekt projekt, String name, int nummer) {
        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName(name);
        paket.setBeschreibung("Fiktives Beispielpaket mit Begegnungen im Vereinsumfeld.");
        paket.setPreisChf(new BigDecimal("750.00"));
        paket.setSortierung(nummer);
        paket.setAktiv(true);
        SponsoringPaket gespeichert = paketRepository.save(paket);
        gegenleistungAnwendung.speichere(gespeichert.getId(), musterDorfGegenleistungen(nummer));
    }

    private boolean erstelleMusterDorfEvent(Organisation verein) {
        Optional<Event> vorhandenesEvent = eventRepository.findBySlug(MUSTERDORF_EVENT_SLUG);
        if (vorhandenesEvent.isPresent()) {
            if (!vorhandenesEvent.get().getOrg().getId().equals(verein.getId())) {
                log.warn("DEMO-Anlass übersprungen: Der vorgesehene Anlass-Slug gehört nicht zum Beispielverein.");
                return false;
            }
            return true;
        }
        Event event = new Event();
        event.setOrg(verein);
        event.setName("Turnfest im Musterdorf");
        event.setSlug(MUSTERDORF_EVENT_SLUG);
        event.setBeschreibung("Fiktives Vereinsfest für Bewegung und Begegnung.");
        event.setOrt("Musterdorf");
        event.setDatum(LocalDate.now().plusMonths(3));
        event.setDatumEnde(event.getDatum().plusDays(1));
        eventRepository.save(event);
        return true;
    }

    private void erstelleMusterDorfVerbindung(Organisation partner, Organisation verein, Projekt projekt) {
        boolean bereitsVerbunden = anfrageRepository
                .findByAnfragenderOrgIdAndStatusOrderByCreatedAtDesc(
                        partner.getId(), AnfrageStatus.ANGENOMMEN, List.of(OrgStatus.VERIFIED, OrgStatus.ACTIVE))
                .stream()
                .anyMatch(anfrage -> anfrage.getEmpfaengerOrg().getId().equals(verein.getId()));
        if (bereitsVerbunden) {
            return;
        }

        SponsoringPaket paket = paketRepository.findByProjektIdOrderBySortierungAsc(projekt.getId()).stream()
                .filter(paketKandidat -> paketKandidat.getName().equals("Gemeinsam bewegen"))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Demo-Paket für die Muster-Verbindung fehlt."));
        SponsoringAnfrage anfrage = new SponsoringAnfrage();
        anfrage.setPaket(paket);
        anfrage.setAnfragenderOrg(partner);
        anfrage.setEmpfaengerOrg(verein);
        anfrage.setStatus(AnfrageStatus.ANGENOMMEN);
        anfrage.setNachricht("Fiktive Zusammenarbeit rund um den Vereinsanlass.");
        anfrage.setAntwort("Die Partnerschaft ist bestätigt.");
        anfrage.setBeantwortetAm(Instant.now());
        anfrageRepository.save(anfrage);
    }

    private void ergaenzeFehlendeDemoGegenleistungen() {
        for (int i = 0; i < PROJEKT_BILDER.size(); i++) {
            Projekt projekt = projektRepository.findBySlug(PROJEKT_BILDER.get(i)).orElse(null);
            if (projekt == null || !projekt.getOrg().isBeispiel()) {
                continue;
            }
            for (SponsoringPaket paket : paketRepository.findByProjektIdOrderBySortierungAsc(projekt.getId())) {
                ergaenzeGegenleistungen(paket, i);
            }
        }
        projektRepository.findBySlug(MUSTERDORF_PROJEKT_SLUG)
                .filter(projekt -> projekt.getOrg().isBeispiel())
                .ifPresent(projekt -> {
                    List<SponsoringPaket> pakete =
                            paketRepository.findByProjektIdOrderBySortierungAsc(projekt.getId());
                    for (int i = 0; i < pakete.size(); i++) {
                        ergaenzeGegenleistungen(pakete.get(i), musterDorfGegenleistungen(i));
                    }
                });
    }

    private void ergaenzeGegenleistungen(SponsoringPaket paket, int nummer) {
        ergaenzeGegenleistungen(paket, gegenleistungBeispiele(nummer));
    }

    private void ergaenzeGegenleistungen(SponsoringPaket paket, List<GegenleistungEingabe> beispiele) {
        List<ch.sponsorplatz.gegenleistung.application.GegenleistungView> vorhanden =
                gegenleistungAnwendung.findeNachPaket(paket.getId());
        List<String> vorhandeneCodes = vorhanden.stream()
                .map(ch.sponsorplatz.gegenleistung.application.GegenleistungView::typCode)
                .toList();
        List<GegenleistungEingabe> zusammen = new ArrayList<>(vorhanden.stream()
                .map(g -> new GegenleistungEingabe(
                        g.typCode(), g.reichweitePersonen(), g.reichweiteText(), g.verfuegbarkeit()))
                .toList());
        beispiele.stream()
                .filter(g -> !vorhandeneCodes.contains(g.typCode()))
                .forEach(zusammen::add);
        if (zusammen.size() != vorhanden.size()) {
            gegenleistungAnwendung.speichere(paket.getId(), zusammen);
        }
    }

    private List<GegenleistungEingabe> musterDorfGegenleistungen(int nummer) {
        return nummer == 0
                ? List.of(
                        new GegenleistungEingabe("stand", 40, "Besuchende vor Ort", "Am Turnfest"),
                        new GegenleistungEingabe("bande", 80, "Besuchende am Platz", "Während des Anlasses"))
                : List.of(
                        new GegenleistungEingabe("schnuppertraining", 20, "Interessierte", "Nach Vereinbarung"),
                        new GegenleistungEingabe("website", 300, "Besuchende der Vereinsseite", "Während der Saison"));
    }

    private void erstelleMitgliedschaftWennFehlt(AppUser user, Organisation organisation) {
        if (user.getId() != null
                && !mitgliedschaftRepository.existsByUserIdAndOrgId(user.getId(), organisation.getId())) {
            erstelleMitgliedschaft(user, organisation, Rolle.ORG_OWNER);
        }
    }

    private void benenneDemoOrganisationenUm() {
        for (DemoOrganisationUmbenennung umbenennung : DEMO_ORGANISATIONS_UMBENENNUNGEN) {
            var organisation = orgRepository.findBySlug(umbenennung.alterSlug());
            if (organisation.isEmpty() || !organisation.get().isBeispiel()
                    || orgRepository.existsBySlug(umbenennung.neuerSlug())) {
                continue;
            }

            Organisation zuAendern = organisation.get();
            zuAendern.setName(umbenennung.neuerName());
            zuAendern.setSlug(umbenennung.neuerSlug());
            orgRepository.save(zuAendern);
        }
    }

    private void erstelleDemoDaten() {
        log.info("DEMO-Seed: Erstelle Beispiel-Daten für Demo-Betrieb...");

        // Demo-User (Admin für alle Demos)
        AppUser demoAdmin = erstelleUser("demo@sponsorplatz.ch", "Demo Admin", "demo123", PlatformRolle.PLATFORM_ADMIN);

        // 5 Vereine über verschiedene Health-Branchen
        List<Organisation> vereine = new ArrayList<>();
        vereine.add(erstelleVerein("FC Beispiel Zürich", "fc-beispiel-zuerich", Branche.SPORT,
                "Traditioneller Fussballverein mit 200 Mitgliedern im Herzen von Zürich. Engagement für Jugend- und Seniorensport."));
        vereine.add(erstelleVerein("RehaFit Bern", "rehafit-bern", Branche.REHA,
                "Rehabilitationsverein für Menschen nach Unfällen und Operationen. Bewegungstherapie und Wassergymnastik."));
        vereine.add(erstelleVerein("MindBalance Luzern", "mindbalance-luzern", Branche.MENTAL_HEALTH,
                "Verein für mentale Gesundheit. Meditation, Stressbewältigung und Resilienz-Training in Gruppen."));
        vereine.add(erstelleVerein("VitaFresh Basel", "vitafresh-basel", Branche.ERNAEHRUNG,
                "Ernährungsverein mit Kochkursen, Foodliteracy-Programmen und Schulprojekten rund um gesunde Ernährung."));
        vereine.add(erstelleVerein("Selbsthilfe Aargau", "selbsthilfe-aargau", Branche.SELBSTHILFE,
                "Dachverband für Selbsthilfegruppen im Kanton Aargau. Unterstützung bei chronischen Krankheiten und Sucht."));

        // 3 Sponsor-Orgs (Unternehmen)
        List<Organisation> sponsoren = new ArrayList<>();
        sponsoren.add(erstelleSponsor("Muster Versicherung", "muster-versicherung", SponsorBranche.VERSICHERUNG,
                "Fiktive Krankenversicherung mit Fokus auf Prävention und Gesundheitsförderung."));
        sponsoren.add(erstelleSponsor("Apotheke am Platz", "apotheke-am-platz", SponsorBranche.PHARMA,
                "Beispiel-Apotheke mit Fokus auf Gesundheitsberatung und Prävention."));
        sponsoren.add(erstelleSponsor("Bio Muster Foods", "bio-muster-foods", SponsorBranche.LEBENSMITTEL,
                "Nachhaltiger Lebensmittelhersteller mit Schwerpunkt auf biologischer Produktion."));

        // Mitgliedschaften (Demo-Admin ist überall Owner)
        for (Organisation verein : vereine) {
            erstelleMitgliedschaft(demoAdmin, verein, Rolle.ORG_OWNER);
        }
        for (Organisation sponsor : sponsoren) {
            erstelleMitgliedschaft(demoAdmin, sponsor, Rolle.ORG_OWNER);
        }

        // 10 Projekte (2 pro Verein)
        List<Projekt> projekte = new ArrayList<>();
        projekte.add(erstelleProjekt(vereine.get(0), "Sommerfest 2026", "sommerfest-2026", "Sport",
                "Zürich", "Grosses Vereinsfest mit Turnieren, Live-Musik und Tombola für 500 Gäste.",
                LocalDate.of(2026, 7, 15), LocalDate.of(2026, 7, 15)));
        projekte.add(erstelleProjekt(vereine.get(0), "Junioren-Camp 2026", "junioren-camp-2026", "Jugend",
                "Zürich", "Einwöchiges Fussball-Camp für 80 Kinder zwischen 8 und 14 Jahren.",
                LocalDate.of(2026, 8, 5), LocalDate.of(2026, 8, 11)));
        projekte.add(erstelleProjekt(vereine.get(1), "Aqua-Reha-Programm", "aqua-reha-programm", "Rehabilitation",
                "Bern", "12-wöchiges Wassergymnastik-Programm für Patientinnen nach Knie- und Hüft-OPs.",
                LocalDate.of(2026, 9, 1), LocalDate.of(2026, 11, 30)));
        projekte.add(erstelleProjekt(vereine.get(1), "Bewegungstag für alle", "bewegungstag-fuer-alle", "Inklusion",
                "Bern", "Offener Aktionstag mit barrierefreien Bewegungsangeboten für Jung und Alt.",
                LocalDate.of(2026, 6, 20), LocalDate.of(2026, 6, 20)));
        projekte.add(erstelleProjekt(vereine.get(2), "Achtsamkeits-Retreat", "achtsamkeits-retreat", "Mental Health",
                "Luzern", "Wochenend-Retreat mit Meditation, Yoga und Stressmanagement-Workshops.",
                LocalDate.of(2026, 10, 4), LocalDate.of(2026, 10, 6)));
        projekte.add(erstelleProjekt(vereine.get(2), "Resilienz-Kurs Herbst", "resilienz-kurs-herbst", "Prävention",
                "Luzern", "8-teiliger Abendkurs zur Stärkung der psychischen Widerstandskraft.",
                LocalDate.of(2026, 9, 10), LocalDate.of(2026, 11, 5)));
        projekte.add(erstelleProjekt(vereine.get(3), "Kochkurs Herbst/Winter", "kochkurs-herbst-winter", "Ernährung",
                "Basel", "Saisonale Kochkurse mit Fokus auf regionale, gesunde Lebensmittel.",
                LocalDate.of(2026, 10, 1), LocalDate.of(2027, 2, 28)));
        projekte.add(erstelleProjekt(vereine.get(3), "Schulprojekt Gesund Essen", "schulprojekt-gesund-essen", "Bildung",
                "Basel", "Foodliteracy-Programm für 3 Primarschulen mit 500 Kindern.",
                LocalDate.of(2026, 8, 19), LocalDate.of(2027, 6, 30)));
        projekte.add(erstelleProjekt(vereine.get(4), "Peer-Beratungs-Netzwerk", "peer-beratungs-netzwerk", "Selbsthilfe",
                "Aarau", "Aufbau eines Peer-Beratungsnetzwerks mit ausgebildeten Betroffenen.",
                LocalDate.of(2026, 7, 1), LocalDate.of(2027, 6, 30)));
        projekte.add(erstelleProjekt(vereine.get(4), "Jahrestagung Selbsthilfe", "jahrestagung-selbsthilfe", "Vernetzung",
                "Aarau", "Nationale Tagung mit 200 Teilnehmenden, Workshops und Podiumsdiskussion.",
                LocalDate.of(2026, 11, 15), LocalDate.of(2026, 11, 15)));

        // Sponsoring-Pakete (je 1 pro Projekt)
        List<SponsoringPaket> pakete = new ArrayList<>();
        for (int i = 0; i < projekte.size(); i++) {
            pakete.add(erstellePaket(projekte.get(i), i));
        }

        // Beispiel-Anfragen (Status-Mix)
        erstelleAnfrage(pakete.get(0), sponsoren.get(0), vereine.get(0), AnfrageStatus.ANGENOMMEN,
                "Wir unterstützen gerne Ihr Sommerfest.", "Vielen Dank, wir freuen uns auf die Zusammenarbeit!");
        erstelleAnfrage(pakete.get(2), sponsoren.get(0), vereine.get(1), AnfrageStatus.ANGENOMMEN,
                "Prävention durch Reha passt perfekt zu uns.", "Wunderbar, Details folgen per Mail.");
        erstelleAnfrage(pakete.get(4), sponsoren.get(1), vereine.get(2), AnfrageStatus.NEU,
                "Achtsamkeit ist uns als Apotheke wichtig.", null);
        erstelleAnfrage(pakete.get(6), sponsoren.get(2), vereine.get(3), AnfrageStatus.ANGENOMMEN,
                "Ernährung und Bio — perfekte Synergie!", "Super, wird ein tolles Projekt!");
        erstelleAnfrage(pakete.get(8), sponsoren.get(1), vereine.get(4), AnfrageStatus.NEU,
                "Selbsthilfe liegt uns am Herzen.", null);

        log.info("DEMO-Seed: {} Vereine, {} Sponsor-Orgs, {} Projekte, {} Anfragen erstellt.",
                vereine.size(), sponsoren.size(), projekte.size(), 5);
    }

    private void erstelleDemoBilder() {
        List<String> projektBilder = new java.util.ArrayList<>(PROJEKT_BILDER);
        projektBilder.add(MUSTERDORF_PROJEKT_SLUG);
        for (String slug : projektBilder) {
            projektRepository.findBySlug(slug).ifPresentOrElse(
                    projekt -> {
                        if (projekt.getOrg().isBeispiel()) {
                            erstelleBildWennFehlt("projekte", slug, ".jpg", EntityTyp.PROJEKT,
                                    projekt.getId(), AssetTyp.COVER);
                        }
                    },
                    () -> log.warn("DEMO-Bild übersprungen: Projekt-Slug {} fehlt.", slug));
        }
        for (String slug : ORGANISATIONS_BILDER) {
            orgRepository.findBySlug(slug).ifPresentOrElse(
                    organisation -> {
                        if (organisation.isBeispiel()) {
                            erstelleBildWennFehlt("organisationen", slug, ".svg", EntityTyp.ORGANISATION,
                                    organisation.getId(), AssetTyp.LOGO);
                        }
                    },
                    () -> log.warn("DEMO-Bild übersprungen: Organisations-Slug {} fehlt.", slug));
        }
        eventRepository.findBySlug(MUSTERDORF_EVENT_SLUG).ifPresentOrElse(
                event -> {
                    if (event.getOrg().isBeispiel()) {
                        erstelleBildWennFehlt("projekte", MUSTERDORF_PROJEKT_SLUG, ".jpg",
                                EntityTyp.EVENT, event.getId(), AssetTyp.COVER);
                    }
                },
                () -> log.warn("DEMO-Bild übersprungen: Anlass-Slug {} fehlt.", MUSTERDORF_EVENT_SLUG));
    }

    private void erstelleBildWennFehlt(String ordner, String slug, String dateiendung, EntityTyp entityTyp,
                                       UUID entityId, AssetTyp assetTyp) {
        boolean vorhanden = medienAssetService.findeNachEntity(entityTyp, entityId).stream()
                .anyMatch(asset -> asset.getAssetTyp() == assetTyp);
        if (vorhanden) {
            return;
        }

        String dateiname = slug + dateiendung;
        ClassPathResource datei = new ClassPathResource("seed/demo-bilder/" + ordner + "/" + dateiname);
        if (!datei.exists()) {
            log.warn("DEMO-Bild übersprungen: Ressource für Slug {} fehlt.", slug);
            return;
        }

        try (InputStream inhalt = datei.getInputStream()) {
            medienAssetService.speichereBytes(inhalt.readAllBytes(), dateiname, contentTypeFuerDatei(dateiname),
                    entityTyp, entityId, assetTyp);
        } catch (IOException e) {
            throw new IllegalStateException("Demo-Bild konnte nicht gelesen werden.", e);
        }
    }

    private String contentTypeFuerDatei(String dateiname) {
        if (dateiname.endsWith(".jpg")) {
            return "image/jpeg";
        }
        if (dateiname.endsWith(".svg")) {
            return "image/svg+xml";
        }
        throw new IllegalArgumentException("Unbekannte Dateiendung für Demo-Bild.");
    }

    private AppUser erstelleUser(String email, String name, String passwort, PlatformRolle rolle) {
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setAnzeigename(name);
        user.setPasswortHash(encoder.encode(passwort));
        user.setAktiv(true);
        user.setEmailVerifiziert(true);
        user.setPlatformRolle(rolle);
        return userRepository.save(user);
    }

    private Organisation erstelleVerein(String name, String slug, Branche branche, String beschreibung) {
        Organisation org = new Organisation();
        org.setName(name);
        org.setSlug(slug);
        org.setTyp(OrgTyp.VEREIN);
        org.setBranche(branche);
        org.setBeschreibung(beschreibung);
        org.setStatus(OrgStatus.VERIFIED);
        org.setBeispiel(true);
        return orgRepository.save(org);
    }

    private record DemoVereinsprofil(
            VereinsSportart sportart, int mitgliederzahl, String plz, String ort) {
    }

    // Ein Unternehmen trägt die Sponsor-Branche, nicht die Vereins-Branche
    // (wie OrganisationService; die Datenbank verlangt es mit chk_branche_pro_typ).
    private Organisation erstelleSponsor(String name, String slug, SponsorBranche sponsorBranche, String beschreibung) {
        Organisation org = new Organisation();
        org.setName(name);
        org.setSlug(slug);
        org.setTyp(OrgTyp.UNTERNEHMEN);
        org.setSponsorBranche(sponsorBranche);
        org.setBeschreibung(beschreibung);
        org.setStatus(OrgStatus.VERIFIED);
        org.setBeispiel(true);
        return orgRepository.save(org);
    }

    private void erstelleMitgliedschaft(AppUser user, Organisation org, Rolle rolle) {
        Mitgliedschaft m = new Mitgliedschaft();
        m.setUser(user);
        m.setOrg(org);
        m.setRolle(rolle);
        mitgliedschaftRepository.save(m);
    }

    private Projekt erstelleProjekt(Organisation org, String name, String slug, String kategorie,
                                    String ort, String beschreibung, LocalDate start, LocalDate ende) {
        Projekt p = new Projekt();
        p.setOrg(org);
        p.setName(name);
        p.setSlug(slug);
        p.setKategorie(kategorie);
        p.setOrt(ort);
        p.setBeschreibung(beschreibung);
        p.setStartDatum(start);
        p.setEndDatum(ende);
        p.setSichtbarkeit(Sichtbarkeit.OEFFENTLICH);
        p.setVeroeffentlichtAm(Instant.now());
        return projektRepository.save(p);
    }

    private SponsoringPaket erstellePaket(Projekt projekt, int nummer) {
        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName("Gold-Sponsor");
        paket.setBeschreibung("Sichtbarkeit und Begegnungen am Vereinsanlass.");
        paket.setPreisChf(new BigDecimal("5000.00"));
        paket.setAktiv(true);
        SponsoringPaket gespeichert = paketRepository.save(paket);
        gegenleistungAnwendung.speichere(gespeichert.getId(), gegenleistungBeispiele(nummer));
        return gespeichert;
    }

    private List<GegenleistungEingabe> gegenleistungBeispiele(int nummer) {
        return switch (nummer % 3) {
            case 0 -> List.of(
                    new GegenleistungEingabe("stand", 500, "Gäste am Anlass", "1 Standaktion pro Anlass"));
            case 1 -> List.of(
                    new GegenleistungEingabe("newsletter", 200, "Mitglieder", "1 Versand pro Saison"),
                    new GegenleistungEingabe("bande", 500, "Besuchende am Platz", "Während der Saison"));
            default -> List.of(
                    new GegenleistungEingabe("schnuppertraining", 30, "Teilnehmende", "1 Training pro Saison"),
                    new GegenleistungEingabe("mitgliedervorteil", 200, "Mitglieder", "Während der Saison"),
                    new GegenleistungEingabe("website", 1000, "Website-Aufrufe", "Ganzjährig"));
        };
    }

    private void erstelleAnfrage(SponsoringPaket paket, Organisation anfragender, Organisation empfaenger,
                                 AnfrageStatus status, String nachricht, String antwort) {
        SponsoringAnfrage anfrage = new SponsoringAnfrage();
        anfrage.setPaket(paket);
        anfrage.setAnfragenderOrg(anfragender);
        anfrage.setEmpfaengerOrg(empfaenger);
        anfrage.setStatus(status);
        anfrage.setNachricht(nachricht);
        anfrage.setAntwort(antwort);
        anfrage.setKontaktName("Demo Kontakt");
        anfrage.setKontaktEmail("demo@sponsorplatz.ch");
        if (status == AnfrageStatus.ANGENOMMEN || status == AnfrageStatus.ABGELEHNT) {
            anfrage.setBeantwortetAm(Instant.now());
        }
        anfrageRepository.save(anfrage);
    }

    record DemoOrganisationUmbenennung(String alterSlug, String neuerName, String neuerSlug) {}
}

