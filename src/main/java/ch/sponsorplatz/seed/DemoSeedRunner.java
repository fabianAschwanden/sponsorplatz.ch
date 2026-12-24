package ch.sponsorplatz.seed;

import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.anfrage.AnfrageStatus;
import ch.sponsorplatz.anfrage.SponsoringAnfrage;
import ch.sponsorplatz.anfrage.SponsoringAnfrageRepository;
import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.organisation.*;
import ch.sponsorplatz.projekt.*;
import ch.sponsorplatz.sponsorart.application.SponsorArtAnwendung;
import ch.sponsorplatz.sponsorart.domain.SponsorArt;
import ch.sponsorplatz.sponsorart.domain.MarkenProgramm;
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
            "bio-muster-foods"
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

    public DemoSeedRunner(AppUserRepository userRepository,
                          OrganisationRepository orgRepository,
                          MitgliedschaftRepository mitgliedschaftRepository,
                          ProjektRepository projektRepository,
                          SponsoringPaketRepository paketRepository,
                          SponsoringAnfrageRepository anfrageRepository,
                          GegenleistungPaketAnwendung gegenleistungAnwendung,
                          MedienAssetService medienAssetService,
                          PasswordEncoder encoder,
                          SponsorArtAnwendung sponsorArtAnwendung) {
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
    }

    @Override
    public void run(String... args) {
        if (orgRepository.findBySlug(IDEMPOTENZ_SLUG).isEmpty()) {
            erstelleDemoDaten();
        } else {
            log.info("DEMO-Seed: Daten existieren bereits (Slug {} vorhanden) — übersprungen.", IDEMPOTENZ_SLUG);
        }

        benenneDemoOrganisationenUm();
        erstelleDemoSponsorArten();
        erstelleDemoBilder();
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
    }

    private void benenneDemoOrganisationenUm() {
        for (DemoOrganisationUmbenennung umbenennung : DEMO_ORGANISATIONS_UMBENENNUNGEN) {
            var organisation = orgRepository.findBySlug(umbenennung.alterSlug());
            if (organisation.isEmpty() || orgRepository.existsBySlug(umbenennung.neuerSlug())) {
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
        for (String slug : PROJEKT_BILDER) {
            projektRepository.findBySlug(slug).ifPresentOrElse(
                    projekt -> erstelleBildWennFehlt("projekte", slug, ".jpg", EntityTyp.PROJEKT,
                            projekt.getId(), AssetTyp.COVER),
                    () -> log.warn("DEMO-Bild übersprungen: Projekt-Slug {} fehlt.", slug));
        }
        for (String slug : ORGANISATIONS_BILDER) {
            orgRepository.findBySlug(slug).ifPresentOrElse(
                    organisation -> erstelleBildWennFehlt("organisationen", slug, ".svg", EntityTyp.ORGANISATION,
                            organisation.getId(), AssetTyp.LOGO),
                    () -> log.warn("DEMO-Bild übersprungen: Organisations-Slug {} fehlt.", slug));
        }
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
        return orgRepository.save(org);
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
        List<GegenleistungEingabe> beispiele = switch (nummer % 3) {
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
        gegenleistungAnwendung.speichere(gespeichert.getId(), beispiele);
        return gespeichert;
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

