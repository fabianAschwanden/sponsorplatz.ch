package ch.sponsorplatz.e2e;

import ch.sponsorplatz.anlass.application.AnlassService;
import ch.sponsorplatz.anfrage.SponsoringAnfrageService;
import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.benutzer.TotpService;
import ch.sponsorplatz.engagement.application.EngagementAbfragen;
import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.lead.application.LeadEingangPort;
import ch.sponsorplatz.lead.application.LeadEingabe;
import ch.sponsorplatz.lead.domain.LeadQuelle;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.organisation.SponsorBranche;
import ch.sponsorplatz.organisation.VereinsSportart;
import ch.sponsorplatz.projekt.AssetTyp;
import ch.sponsorplatz.projekt.EntityTyp;
import ch.sponsorplatz.projekt.Event;
import ch.sponsorplatz.projekt.EventRepository;
import ch.sponsorplatz.projekt.MedienAssetService;
import ch.sponsorplatz.projekt.Projekt;
import ch.sponsorplatz.projekt.ProjektRepository;
import ch.sponsorplatz.projekt.Sichtbarkeit;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.projekt.SponsoringPaketRepository;
import ch.sponsorplatz.region.application.RegionVerwaltung;
import ch.sponsorplatz.region.application.RegionView;
import ch.sponsorplatz.region.domain.Stufe;
import ch.sponsorplatz.sponsorart.application.SponsorArtAnwendung;
import ch.sponsorplatz.sponsorart.domain.SponsorArt;
import ch.sponsorplatz.shared.config.Formular;
import ch.sponsorplatz.shared.config.FormularDrosselungService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteAblage;
import ch.sponsorplatz.vorteilsseite.application.BeitragAblagePort;
import ch.sponsorplatz.vorteilsseite.application.PartnerbetriebAblagePort;
import ch.sponsorplatz.vorteilsseite.domain.Beitrag;
import ch.sponsorplatz.vorteilsseite.domain.Partnerbetrieb;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteService;
import ch.sponsorplatz.vorteilsseite.domain.Kurzlink;
import ch.sponsorplatz.vorteilsseite.domain.Vorteil;
import ch.sponsorplatz.vorteilsseite.domain.VorteilArt;
import ch.sponsorplatz.vorteilsseite.domain.VorteilZielgruppe;
import ch.sponsorplatz.vorteilsseite.domain.Vorteilsseite;
import ch.sponsorplatz.vorteilsseite.domain.VorteilsseiteStatus;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.ColorScheme;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.ReducedMotion;
import com.microsoft.playwright.options.ScreenshotType;
import com.microsoft.playwright.options.WaitUntilState;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Accessibility-Smoke-Suite — lädt jede öffentliche Hauptseite, injiziert
 * {@code axe-core} und prüft auf WCAG-2.1-AA-Verletzungen mit Severity
 * {@code serious} oder {@code critical}.
 *
 * <p>Zweck:
 * <ul>
 *   <li>Schweizer DSG-/Behindertengleichstellungs-Vorgaben: öffentliche
 *       Web-Angebote sollten WCAG-2.1-AA erfüllen.</li>
 *   <li>Pilot-Vorbereitung: Vor dem ersten Echtbenutzer-Onboarding einen
 *       Baseline-Check.</li>
 *   <li>Regression-Schutz: bei neuen Templates fällt der CI-Lauf rot aus,
 *       wenn die a11y-Grundwerte unterschritten werden.</li>
 * </ul>
 *
 * <p>Geprüfte Seiten (public, ohne Auth):
 * <ul>
 *   <li>{@code /} — Vereinsstartseite</li>
 *   <li>{@code /sponsoren} — Sponsorenseite</li>
 *   <li>{@code /login} — Authentifizierungs-Einstieg</li>
 *   <li>{@code /kontakt} — Anfrage-Funnel</li>
 *   <li>{@code /pilot} und {@code /pilot/bestaetigung} — Pilot-Anfrage</li>
 *   <li>{@code /impressum}, {@code /datenschutz}, {@code /agb} — Legal-Pages</li>
 * </ul>
 *
 * <p>Auth-pflichtige Seiten (Phase 13.1, Backlog-V40) — Login via
 * {@code dev@sponsorplatz.ch}/{@code dev} aus dem {@code DevSeedRunner}:
 * <ul>
 *   <li>{@code /dashboard} — Eingelogged-Hub</li>
 *   <li>{@code /aufgaben} — Task-Inbox</li>
 *   <li>{@code /meine-anfragen} — Anfrage-Übersicht</li>
 *   <li>{@code /einstellungen} — Profil + Sicherheit + 2FA-Eingang</li>
 *   <li>{@code /admin/regionen} — Regionen und Freischaltungsstufen</li>
 *   <li>{@code /organisationen/{slug}/projekte/{slug}/pakete/{id}/bearbeiten} — Gegenleistungen</li>
 * </ul>
 *
 * <p>{@code /onboarding} wurde aus dem Auth-Suite-Coverage bewusst raus-
 * gehalten: der Dev-Seed-User ist {@code PLATFORM_ADMIN} und wird vom
 * {@code OnboardingController} grundsätzlich auf {@code /dashboard}
 * umgeleitet (Plattform-Admins durchlaufen kein Onboarding). Ein
 * dedizierter Non-Admin-Test-User ist Folge-Arbeit (TODO via
 * E2EFixtures).
 *
 * <p>Liegt im {@code e2e}-Paket, läuft via {@code mvn verify -P e2e -Dit.test=A11ySmokeIT}.
 *
 * <p>Test-IDs: A11Y-01..11 (existing pages), A11Y-12..13 (pilot pages), A11Y-28 (Gegenleistungen),
 * and A11Y-29 (logged-in responsive design).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT,
        properties = {"server.port=18086", "sponsorplatz.basis-url=http://localhost:18086"})
@ActiveProfiles({"dev", "funktionen-an"})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.DisplayName.class)
class A11ySmokeIT {

    /**
     * axe-core wird als inline-Script in die Seite injiziert (CSP blockiert
     * Cross-Origin-Scripts vom CDN; {@code 'unsafe-inline'} ist im script-src
     * aber erlaubt — daher Source als String, nicht via URL).
     */
    private static final String AXE_RESOURCE = "/a11y/axe.min.js";

    /** Maximal-Severity, die wir noch tolerieren. Alles ab serious bricht. */
    private static final List<String> BLOCKING_IMPACTS = List.of("serious", "critical");

    /**
     * Bekannte axe-Regel-IDs, die wir aktuell tolerieren — als Baseline für
     * den Pilot-Launch. Wer hier etwas hinzufügt, muss in
     * {@code docs/a11y-bekannt.md} eine Begründung + Plan zur Behebung
     * dokumentieren. Aktuell leer — Coral-Text-Farben wurden auf
     * accessible {@code --dash-coral-text} umgestellt (≥4.5:1).
     */
    private static final List<String> ZUGELASSENE_IDS = List.of();

    private Playwright playwright;
    private Browser browser;
    private BrowserContext context;
    private BrowserContext authContext;
    private BrowserContext leadAuthContext;
    private String axeSource;
    private String dynamischeVorteilsseitePfad;
    private String vorteilsseitePflegePfad;
    private String vorteilsseiteTeilenPfad;
    private String vorteilsseiteReichweitePfad;
    private String gegenleistungBearbeitenPfad;
    private String vereinsprofilPfad;
    private String vereinsprofilBearbeitenPfad;
    private String anlassPfad;
    private String anlassBearbeitenPfad;
    private String anlassSeitePfad;
    private String anlassKontaktPfad;
    private String anlassSeiteVerwaltungPfad;
    private String regionSchaufensterPfad;
    private String engagementSchaufensterPflegePfad;
    private String anfrageFormPfad;
    private String leadListePfad;
    private UUID a11yLeadId;
    private AppUser a11yZweiFaktorKonto;
    private String cockpitPfad;
    private String organisationsLoeschauftragPfad;
    private static final String PILOT_EINLADUNGEN_PFAD = "/crm/muster-versicherung/einladungen";
    private List<String> engagementPfade;
    private SponsorArtSeitenPfade sponsorArtSeitenPfade;

    @Autowired private AppUserRepository benutzer;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private MitgliedschaftService mitgliedschaften;
    @Autowired private ProjektRepository projekte;
    @Autowired private EventRepository anlaesse;
    @Autowired private MedienAssetService medienAssetService;
    @Autowired private SponsoringPaketRepository pakete;
    @Autowired private SponsoringAnfrageService anfragen;
    @Autowired private EngagementAbfragen engagements;
    @Autowired private GegenleistungPaketAnwendung gegenleistungen;
    @Autowired private SponsorArtAnwendung sponsorArten;
    @Autowired private VorteilsseiteAblage vorteilsseiten;
    @Autowired private BeitragAblagePort beitraege;
    @Autowired private PartnerbetriebAblagePort partnerbetriebe;
    @Autowired private E2EFixtures fixtures;
    @Autowired private RegionVerwaltung regionen;
    @Autowired private LeadEingangPort leadEingang;
    @Autowired private AnlassService anlassSeiten;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwortEncoder;
    @Autowired private TotpService totpService;
    @Autowired private FormularDrosselungService formularDrosselung;

    @Value("${server.port:18086}")
    private int port;

    @BeforeAll
    void setUpBrowser() throws IOException {
        dynamischeVorteilsseitePfad = erstelleDynamischeVorteilsseite();
        gegenleistungBearbeitenPfad = erstelleGegenleistungBearbeitenPfad();
        erstelleVereinsprofilPfade();
        sponsorArtSeitenPfade = erstelleSponsorArtSeitenPfade();
        if (organisationen.findBySlug("muster-versicherung").isEmpty()) {
            fixtures.seedeTestSponsor();
        }
        var sponsorId = organisationen.findBySlug("muster-versicherung").orElseThrow().getId();
        a11yLeadId = leadEingang.legeKontaktAn(new LeadEingabe(
                sponsorId,
                LeadQuelle.EMPFEHLUNG,
                "VEREIN",
                UUID.randomUUID(),
                "Beispielvorname",
                "Beispielnachname",
                null,
                "a11y-kontakt@example.test"), true, "Testwortlaut").leadId();
        engagementPfade = erstelleEngagementPfade();
        engagementSchaufensterPflegePfad = engagementPfade.get(1);
        regionSchaufensterPfad = konfiguriereSchaufensterFuerA11y();
        organisationsLoeschauftragPfad = erstelleOrganisationsLoeschauftragPfad();
        schaltePaketsucheFuerA11yFrei();
        leadListePfad = "/organisationen/muster-versicherung/kontakte";
        cockpitPfad = "/organisationen/muster-versicherung/cockpit";
        a11yZweiFaktorKonto = erstelleZweiFaktorKonto();
        playwright = Playwright.create();
        browser = playwright.chromium().launch();
        context = browser.newContext();
        authContext = browser.newContext();
        leadAuthContext = browser.newContext();
        try (var in = getClass().getResourceAsStream(AXE_RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException(
                        "axe.min.js fehlt im Classpath unter " + AXE_RESOURCE
                                + " — bitte erneut herunterladen (siehe Test-Doku)");
            }

            axeSource = new String(in.readAllBytes());
        }
        loginAuthContext();
        loginLeadAuthContext();
    }

    private void schaltePaketsucheFuerA11yFrei() {
        var admin = benutzer.findByEmail("dev@sponsorplatz.ch").orElseThrow();
        RegionView pilot = regionen.alleRegionen(admin.getId()).stream()
                .filter(region -> region.code().equals("pilot"))
                .findFirst()
                .orElseThrow();
        if (!pilot.freigeschalteteStufen().contains(Stufe.FINDEN_UND_ZUSAGEN)) {
            regionen.schalteStufe(pilot.id(), Stufe.FINDEN_UND_ZUSAGEN, true, admin.getId());
        }
    }

    /**
     * Loggt den Dev-Seed-User in {@link #authContext} ein. Session-Cookie
     * bleibt für alle Auth-Tests bestehen.
     */
    private void loginAuthContext() {
        try (Page page = authContext.newPage()) {
            page.navigate("http://localhost:" + port + "/login");
            page.locator("#username").fill("dev@sponsorplatz.ch");
            page.locator("#password").fill("dev");
            page.locator("button[type=submit]").first().click();
            page.waitForFunction("() => !location.pathname.endsWith('/login')");
        }
    }

    private void loginLeadAuthContext() {
        try (Page page = leadAuthContext.newPage()) {
            page.navigate("http://localhost:" + port + "/login");
            page.locator("#username").fill(E2EFixtures.SPONSOR_EMAIL);
            page.locator("#password").fill(E2EFixtures.SPONSOR_PASSWORT);
            page.locator("button[type=submit]").first().click();
            page.waitForFunction("() => !location.pathname.endsWith('/login')");
        }
    }

    private AppUser erstelleZweiFaktorKonto() {
        AppUser konto = new AppUser();
        konto.setEmail("a11y-" + UUID.randomUUID() + "@example.test");
        konto.setPasswortHash(passwortEncoder.encode("A11y-Test-Passwort-2026!"));
        konto.setAnzeigename("Beispielkonto");
        konto.setEmailVerifiziert(true);
        konto.setPlatformRolle(PlatformRolle.PLATFORM_ADMIN);
        konto.setTotpSecret(totpService.generateSecret());
        konto.setTotpAktiviertAm(Instant.now());
        konto.setTotpBackupCodesHashed("[]");
        return benutzer.saveAndFlush(konto);
    }

    @AfterAll
    void tearDownBrowser() {
        if (a11yLeadId != null) {
            UUID einwilligungId = jdbc.queryForObject(
                    "select einwilligung_id from lead where id = ?", UUID.class, a11yLeadId);
            jdbc.update("delete from lead where id = ?", a11yLeadId);
            jdbc.update("delete from einwilligung where id = ?", einwilligungId);
        }
        if (a11yZweiFaktorKonto != null) {
            benutzer.delete(a11yZweiFaktorKonto);
        }
        if (authContext != null) authContext.close();
        if (leadAuthContext != null) leadAuthContext.close();
        if (context != null) context.close();
        if (browser != null) browser.close();
        if (playwright != null) playwright.close();
    }

    @Test
    @DisplayName("A11Y-01: Home / hat keine kritischen WCAG-Verstösse")
    void home() {
        pruefeSeite("/");
    }

    @Test
    @DisplayName("Bestätigungsseite: Formular, Fehler und Absenden bleiben hell und dunkel barrierefrei")
    void verifizierungsseiteIstZugaenglich() {
        for (String pfad : List.of("/verifizieren", "/verifizieren?token=ungueltig")) {
            for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
                for (int breite : List.of(320, 360, 1280)) {
                    try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                            .setViewportSize(breite, 800)
                            .setColorScheme(farbschema));
                         Page page = kontext.newPage()) {
                        page.navigate("http://localhost:" + port + pfad);
                        assertThat(page.locator("h1").count())
                                .as("%s hat genau eine Hauptüberschrift", pfad)
                                .isEqualTo(1);
                        pruefeVerifizierungsTitel(page, pfad, breite);
                        assertThat((Boolean) page.evaluate(
                                "() => document.documentElement.scrollWidth <= window.innerWidth"))
                                .as("%s darf bei %d px und %s nicht horizontal überlaufen",
                                        pfad, breite, farbschema)
                                .isTrue();
                        pruefeAxe(page, "verifizieren-" + breite + "-" + farbschema.name());
                        if (breite == 1280 && pfad.equals("/verifizieren")) {
                            try (Page referenz = kontext.newPage()) {
                                referenz.navigate("http://localhost:" + port + "/passwort-vergessen");
                                String referenzGroesse = referenz.locator(".public-auth-card h1")
                                        .evaluate("element => getComputedStyle(element).fontSize").toString();
                                assertThat(page.locator(".verifizierung-titel").first()
                                        .evaluate("element => getComputedStyle(element).fontSize").toString())
                                        .isEqualTo(referenzGroesse);
                            }
                        }
                    }
                }
            }
        }

        for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
            for (int breite : List.of(320, 360, 1280)) {
                try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                        .setViewportSize(breite, 800)
                        .setColorScheme(farbschema));
                     Page page = kontext.newPage()) {
                    page.navigate("http://localhost:" + port + "/verifizieren");
                    page.locator("#email").fill("a11y-kontakt@example.test");
                    page.locator("form button[type='submit']").click();
                    page.locator("[role='status']").waitFor();
                    assertThat(page.locator("h1").count()).isEqualTo(1);
                    pruefeVerifizierungsTitel(page, "nach dem Absenden", breite);
                    pruefeAxe(page, "verifizieren-gesendet-" + breite + "-" + farbschema.name());
                }
            }
        }

        for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
            for (int breite : List.of(320, 360, 1280)) {
                AppUser konto = erstelleVerifizierungsKonto();
                try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                        .setViewportSize(breite, 800)
                        .setColorScheme(farbschema));
                     Page page = kontext.newPage()) {
                    page.navigate("http://localhost:" + port + "/verifizieren?token="
                            + konto.getVerifikationsToken());
                    assertThat(page.locator("h1").count()).isEqualTo(1);
                    pruefeVerifizierungsTitel(page, "nach der Bestätigung", breite);
                    pruefeAxe(page, "verifizieren-bestaetigt-" + breite + "-" + farbschema.name());
                } finally {
                    benutzer.delete(konto);
                }
            }
        }
    }

    private void pruefeVerifizierungsTitel(Page page, String zustand, int breite) {
        assertThat((Boolean) page.evaluate("""
                () => {
                    const card = document.querySelector(".public-auth-card");
                    const titles = [...card.querySelectorAll(".verifizierung-titel")]
                        .filter(title => title.getClientRects().length > 0);
                    const box = card.getBoundingClientRect();
                    const style = getComputedStyle(card);
                    const links = box.left + parseFloat(style.paddingLeft);
                    const rechts = box.right - parseFloat(style.paddingRight);
                    return titles.length > 0 && titles.every(title => {
                        const textRange = document.createRange();
                        textRange.selectNodeContents(title);
                        const withinCard = [...textRange.getClientRects()]
                            .every(rect => rect.left >= links && rect.right <= rechts);
                        const text = title.firstChild;
                        const wordPosition = text?.textContent?.indexOf("Bestätigungslink") ?? -1;
                        if (wordPosition < 0) return withinCard;
                        const wordRange = document.createRange();
                        wordRange.setStart(text, wordPosition);
                        wordRange.setEnd(text, wordPosition + "Bestätigungslink".length);
                        return withinCard && wordRange.getClientRects().length === 1;
                    });
                }
                """))
                .as("Titel bleiben im Zustand %s bei %d px im Karten-Innenabstand; «Bestätigungslink» bleibt ungetrennt",
                        zustand, breite)
                .isTrue();
    }

    private AppUser erstelleVerifizierungsKonto() {
        AppUser konto = new AppUser();
        konto.setEmail("a11y-verifizierung-" + UUID.randomUUID() + "@example.test");
        konto.setPasswortHash(passwortEncoder.encode("A11y-Test-Passwort-2026!"));
        konto.setAnzeigename("Beispielkonto");
        konto.setEmailVerifiziert(false);
        konto.setAktiv(true);
        konto.setPlatformRolle(PlatformRolle.PLATFORM_ADMIN);
        konto.setVerifikationsToken(UUID.randomUUID().toString());
        konto.setTokenGueltigBis(Instant.now().plusSeconds(3600));
        return benutzer.saveAndFlush(konto);
    }

    @Test
    @DisplayName("Sponsor-Registrierung behält ihren eigenen Titelstil")
    void sponsorRegistrierungBehaltTitelstil() {
        for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
            for (int breite : List.of(360, 1280)) {
                try (Page page = authContext.newPage()) {
                    page.setViewportSize(breite, 800);
                    page.emulateMedia(new Page.EmulateMediaOptions().setColorScheme(farbschema));
                    page.navigate("http://localhost:" + port + "/sponsor/registrieren");
                    assertThat(page.locator(".public-auth-card h2").count()).isEqualTo(2);
                    assertThat(page.locator(".public-auth-card h2").first().evaluate(
                            "element => getComputedStyle(element).textAlign"))
                            .isEqualTo("start");
                    assertThat(page.locator(".public-auth-card h2").first().evaluate(
                            "element => getComputedStyle(element).fontFamily"))
                            .isEqualTo(page.locator(".public-auth-card h1")
                                    .evaluate("element => getComputedStyle(element).fontFamily"));
                    assertThat((Boolean) page.evaluate(
                            "() => document.documentElement.scrollWidth <= window.innerWidth"))
                            .as("Sponsor-Registrierung darf bei %d px und %s nicht horizontal überlaufen",
                                    breite, farbschema)
                            .isTrue();
                    pruefeAxe(page, "sponsor-registrierung-" + breite + "-" + farbschema.name());
                }
            }
        }
    }

    @Test
    @DisplayName("Startseitenvideo: 360 und 1280 px in hell und dunkel ohne Überlauf oder axe-Befund")
    void startseitenvideoIstResponsivUndZugaenglich() {
        for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
            try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                    .setViewportSize(360, 800)
                    .setColorScheme(farbschema));
                 Page page = kontext.newPage()) {
                page.navigate("http://localhost:" + port + "/");
                page.locator(".hero-video video").waitFor();

                for (int breite : List.of(360, 1280)) {
                    page.setViewportSize(breite, 800);
                    assertThat((Boolean) page.evaluate(
                            "() => document.documentElement.scrollWidth <= window.innerWidth"))
                            .as("Die Startseite darf bei %d px und %s nicht horizontal überlaufen",
                                    breite, farbschema)
                            .isTrue();
                    double videoBreite = ((Number) page.locator(".hero-video video")
                            .evaluate("element => element.getBoundingClientRect().width")).doubleValue();
                    double videoHoehe = ((Number) page.locator(".hero-video video")
                            .evaluate("element => element.getBoundingClientRect().height")).doubleValue();
                    assertThat(videoBreite).isGreaterThan(0);
                    assertThat(videoBreite / videoHoehe).isCloseTo(16.0 / 9.0,
                            org.assertj.core.data.Offset.offset(0.02));
                    pruefeAxe(page, "/-video-" + breite + "-" + farbschema.name());

                    if (farbschema == ColorScheme.LIGHT) {
                        page.screenshot(new Page.ScreenshotOptions()
                                .setPath(Path.of("target/video-startseite-" + breite + ".png")));
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("Hilfeseite: 360 und 1280 px in hell und dunkel ohne Überlauf oder axe-Befund")
    void hilfeseiteIstResponsivUndZugaenglich() {
        for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
            try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                    .setViewportSize(360, 800)
                    .setColorScheme(farbschema));
                 Page page = kontext.newPage()) {
                page.navigate("http://localhost:" + port + "/so-funktioniert-es");
                page.locator(".hero-video video").waitFor();

                for (int breite : List.of(360, 1280)) {
                    page.setViewportSize(breite, 800);
                    assertThat((Boolean) page.evaluate(
                            "() => document.documentElement.scrollWidth <= window.innerWidth"))
                            .as("Die Hilfeseite darf bei %d px und %s nicht horizontal überlaufen",
                                    breite, farbschema)
                            .isTrue();
                    Map<?, ?> abstaende = (Map<?, ?>) page.evaluate("""
                            () => {
                              const bereich = document.querySelector('.video-transkript');
                              const [titel, einleitung, liste, schluss] = [
                                bereich.querySelector(':scope > h2'),
                                bereich.querySelector(':scope > p'),
                                bereich.querySelector(':scope > ol'),
                                bereich.querySelector(':scope > p:last-child')
                              ];
                              const luecke = (oben, unten) =>
                                unten.getBoundingClientRect().top - oben.getBoundingClientRect().bottom;
                              return {
                                titelEinleitung: luecke(titel, einleitung),
                                einleitungListe: luecke(einleitung, liste),
                                listeSchluss: luecke(liste, schluss)
                              };
                            }
                            """);
                    for (String abstand : List.of("titelEinleitung", "einleitungListe", "listeSchluss")) {
                        assertThat(((Number) abstaende.get(abstand)).doubleValue())
                                .as("%s Abstand bei %d px und %s", abstand, breite, farbschema)
                                .isEqualTo(24.0);
                    }
                    pruefeAxe(page, "/so-funktioniert-es-" + breite + "-" + farbschema.name());
                }
            }
        }
    }

    @Test
    @DisplayName("A11Y-22: /sponsoren hat keine kritischen WCAG-Verstösse")
    void sponsoren() {
        pruefeSeite("/sponsoren");
    }

    @Test
    @DisplayName("A11Y-25: /kunde/ hat keine kritischen WCAG-Verstösse")
    void vorteilsseite() {
        pruefeSeite("/kunde/");
    }

    @Test
    @DisplayName("A11Y-26: /kunde/ ist am Handy in hell und dunkel zugänglich")
    void vorteilsseiteHandyHellUndDunkel() {
        pruefeOeffentlicheSeiteAmHandy("/kunde/", ColorScheme.LIGHT);
        pruefeOeffentlicheSeiteAmHandy("/kunde/", ColorScheme.DARK);
    }

    @Test
    @DisplayName("Öffentliche Navigation bleibt bei 360 und 1280 px hell und dunkel ohne Seitenüberlauf")
    void oeffentlicheNavigationRolltNichtUeberDieSeite() {
        for (String pfad : List.of("/", "/sponsoren", "/kunde/")) {
            for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
                try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                        .setViewportSize(360, 800)
                        .setColorScheme(farbschema))) {
                    try (Page page = kontext.newPage()) {
                        page.navigate("http://localhost:" + port + pfad);
                        assertThat((Boolean) page.evaluate(
                                "() => document.documentElement.scrollWidth <= window.innerWidth"))
                                .as("%s darf bei 360 px und %s nicht horizontal überlaufen", pfad, farbschema)
                                .isTrue();
                        assertThat(((Number) page.locator(".site-nav a").first()
                                .evaluate("element => element.getBoundingClientRect().height")).doubleValue())
                                .as("Navigationsziele müssen mindestens 44 px hoch sein")
                                .isGreaterThanOrEqualTo(44);
                        fokussiereMitTab(page, ".site-nav a:first-child");
                        pruefeFokusSichtbar(page, ".site-nav a:first-child");
                        assertThat(page.locator(".site-nav a").first()
                                .evaluate("element => getComputedStyle(element).textDecorationLine"))
                                .as("Der Tastaturfokus unterstreicht den Navigationslink")
                                .isEqualTo("underline");
                        page.locator(".site-nav a").first().hover();
                        assertThat(page.locator(".site-nav a").first()
                                .evaluate("element => getComputedStyle(element).textDecorationLine"))
                                .as("Der Mausfokus unterstreicht den Navigationslink")
                                .isEqualTo("underline");
                        pruefeAxe(page, "navigation-" + pfad + "-360px-" + farbschema.name());

                        if (pfad.equals("/")) {
                            String farbname = farbschema == ColorScheme.LIGHT ? "hell" : "dunkel";
                            page.screenshot(new Page.ScreenshotOptions()
                                    .setPath(Path.of("target/navigation-360-" + farbname + ".png")));
                        }

                        page.setViewportSize(1280, 800);
                        assertThat((Boolean) page.evaluate(
                                "() => document.documentElement.scrollWidth <= window.innerWidth"))
                                .as("%s darf bei 1280 px und %s nicht horizontal überlaufen", pfad, farbschema)
                                .isTrue();
                        if (pfad.equals("/")) {
                            String farbname = farbschema == ColorScheme.LIGHT ? "hell" : "dunkel";
                            page.screenshot(new Page.ScreenshotOptions()
                                    .setPath(Path.of("target/navigation-1280-" + farbname + ".png")));
                        }
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("A11Y-27: /kunde/ zeigt Kartenfarben in hell und dunkel")
    void vorteilsseiteFarbenHellUndDunkel() {
        pruefeFarbigeKarten("/kunde/", ColorScheme.LIGHT,
                ".vorteilsseite-uebersicht a", ".vorteil-karte");
        pruefeFarbigeKarten("/kunde/", ColorScheme.DARK,
                ".vorteilsseite-uebersicht a", ".vorteil-karte");
    }

    @Test
    @DisplayName("A11Y-29: Dynamische Vorteilsseite ist auf Handy und Desktop hell und dunkel zugänglich")
    void dynamischeVorteilsseiteHandyUndDesktopHellUndDunkel() {
        for (String vorwahl : List.of("ja", "nein")) {
            String pfad = dynamischeVorteilsseitePfad + "?kunde=" + vorwahl;
            for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
                pruefeOeffentlicheSeiteAmHandy(pfad, farbschema);
                pruefeOeffentlicheSeiteAmDesktop(pfad, farbschema);
                pruefeFarbigeKarten(pfad, farbschema,
                        ".vorteilsseite-uebersicht a", ".vorteil-karte");
            }
        }
    }

    @Test
    @DisplayName("Die nicht vorgewählte Vorteilsseite und /kunde aus der Datenbank sind auf Handy und Desktop zugänglich")
    void nichtVorgewaehlteSeitenHandyUndDesktopHellUndDunkel() {
        for (String pfad : List.of(dynamischeVorteilsseitePfad, "/kunde/")) {
            for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
                pruefeOeffentlicheSeiteAmHandy(pfad, farbschema);
                pruefeOeffentlicheSeiteAmDesktop(pfad, farbschema);
            }
        }
    }

    @Test
    @DisplayName("Die Beratungsfehler bleiben am Handy und Desktop hell und dunkel zugänglich")
    void beratungsfehlerHandyUndDesktopHellUndDunkel() {
        for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
            pruefeBeratungsfehler(360, farbschema);
            pruefeBeratungsfehler(1280, farbschema);
            pruefeAnlassEinwilligungsfehler(360, farbschema, true);
            pruefeAnlassEinwilligungsfehler(1280, farbschema, true);
            pruefeAnlassEinwilligungsfehler(360, farbschema, false);
            pruefeAnlassEinwilligungsfehler(1280, farbschema, false);
            pruefeKontaktwegFehlt(360, farbschema);
            pruefeKontaktwegFehlt(1280, farbschema);
        }
    }

    @Test
    @DisplayName("A11Y-32: Vorteilsseitenpflege ist am Handy hell und dunkel zugänglich")
    void vorteilsseitenpflegeHandyHellUndDunkel() {
        pruefeAuthSeiteMitFarbschema(vorteilsseitePflegePfad, ColorScheme.LIGHT);
        pruefeAuthSeiteMitFarbschema(vorteilsseitePflegePfad, ColorScheme.DARK);
        pruefeAuthSeiteAmHandyOhneHorizontalScrollen(vorteilsseitePflegePfad, ColorScheme.LIGHT);
        pruefeAuthSeiteAmHandyOhneHorizontalScrollen(vorteilsseitePflegePfad, ColorScheme.DARK);
    }

    @Test
    @DisplayName("Teilen-Kit läuft bei 1280 und 360 px nicht über und bleibt hell und dunkel zugänglich")
    void vorteilsseitenTeilenKitHandyUndDesktopHellUndDunkel() {
        for (int breite : List.of(1280, 360)) {
            for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
                try (Page page = authContext.newPage()) {
                    page.setViewportSize(breite, 800);
                    page.emulateMedia(new Page.EmulateMediaOptions().setColorScheme(farbschema));
                    page.navigate("http://localhost:" + port + vorteilsseiteTeilenPfad);
                    assertThat((Boolean) page.evaluate(
                            "() => document.documentElement.scrollWidth <= window.innerWidth"))
                            .as("Das Teilen-Kit darf bei %d px und %s nicht horizontal überlaufen",
                                    breite, farbschema)
                            .isTrue();
                    pruefeAxe(page, vorteilsseiteTeilenPfad + "-" + breite + "-" + farbschema.name());
                }
            }
        }
    }

    @Test
    @DisplayName("Reichweitenübersicht ist am Handy und Desktop hell und dunkel zugänglich")
    void reichweiteHandyUndDesktopHellUndDunkel() {
        for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
            pruefeAuthSeiteMitFarbschema(vorteilsseiteReichweitePfad, farbschema);
            pruefeAuthSeiteAmHandyOhneHorizontalScrollen(vorteilsseiteReichweitePfad, farbschema);
        }
    }

    @Test
    @DisplayName("Die Weiche filtert im Browser ohne Netzwerk, Cookie oder Web Storage")
    void weicheBleibtImBrowser() {
        try (BrowserContext weichenContext = browser.newContext();
             Page page = weichenContext.newPage()) {
            page.navigate("http://localhost:" + port + dynamischeVorteilsseitePfad);
            page.waitForLoadState(LoadState.NETWORKIDLE);
            List<String> anfragen = new ArrayList<>();
            page.onRequest(anfrage -> anfragen.add(anfrage.method() + " " + anfrage.url()));
            List<String> cookiesVorher = weichenContext.cookies().stream()
                    .map(cookie -> cookie.name + "=" + cookie.value)
                    .toList();

            page.locator("[data-weg-waehlen='partnerin']").click();
            assertThat(page.locator("[data-weg-waehlen='partnerin']").getAttribute("aria-pressed"))
                    .isEqualTo("true");
            pruefeSichtbarkeit(page, "[data-weg-hinweis='partnerin']", true);
            pruefeSichtbarkeit(page, "[data-weg-hinweis='anderswo']", false);
            assertThat(page.locator("article[data-zielgruppe='VERSICHERTE']").isVisible()).isTrue();
            assertThat(page.locator("li[data-zielgruppe='VERSICHERTE']").isVisible()).isTrue();
            assertThat(page.locator("[data-weg-nur='partnerin']").isVisible()).isTrue();

            page.locator("[data-weg-waehlen='anderswo']").click();
            assertThat(page.locator("[data-weg-waehlen='anderswo']").getAttribute("aria-pressed"))
                    .isEqualTo("true");
            pruefeSichtbarkeit(page, "[data-weg-hinweis='partnerin']", false);
            pruefeSichtbarkeit(page, "article[data-zielgruppe='ALLE'] "
                    + "[data-weg-hinweis='anderswo']", true);
            assertThat(page.locator("article[data-zielgruppe='VERSICHERTE'] "
                    + "[data-weg-hinweis='anderswo']").isVisible()).isFalse();
            assertThat(page.locator("article[data-zielgruppe='VERSICHERTE']").isVisible()).isFalse();
            assertThat(page.locator("li[data-zielgruppe='VERSICHERTE']").isVisible()).isFalse();
            assertThat(page.locator("[data-weg-nur='partnerin']").isVisible()).isFalse();
            assertThat(anfragen).isEmpty();
            assertThat(weichenContext.cookies().stream()
                    .map(cookie -> cookie.name + "=" + cookie.value).toList()).isEqualTo(cookiesVorher);
            assertThat((Boolean) page.evaluate(
                    "() => localStorage.length === 0 && sessionStorage.length === 0")).isTrue();
        }
    }

    @Test
    @DisplayName("Die Vorwahl wird entfernt und die Seite bleibt ohne JavaScript vollständig")
    void vorwahlUndProgressiveErweiterung() {
        for (String pfad : List.of(dynamischeVorteilsseitePfad, "/kunde/")) {
            try (BrowserContext contextMitVorwahl = browser.newContext();
                 Page pageMitVorwahl = contextMitVorwahl.newPage()) {
                pageMitVorwahl.navigate("http://localhost:" + port + pfad + "?kunde=nein");
                assertThat(pageMitVorwahl.url()).endsWith(pfad);
                assertThat(pageMitVorwahl.locator("[data-weg-waehlen='anderswo']")
                        .getAttribute("aria-pressed")).isEqualTo("true");
                pruefeSichtbarkeit(pageMitVorwahl, "[data-weg-nur='partnerin']", false);
            }
        }

        try (BrowserContext ohneJavaScript = browser.newContext(
                     new Browser.NewContextOptions()
                             .setJavaScriptEnabled(false)
                             .setReducedMotion(ReducedMotion.REDUCE));
             Page pageOhneJavaScript = ohneJavaScript.newPage()) {
            pageOhneJavaScript.navigate("http://localhost:" + port + dynamischeVorteilsseitePfad);
            assertThat(pageOhneJavaScript.locator("#vorteilsseite-weiche").isVisible()).isFalse();
            pruefeSichtbarkeit(pageOhneJavaScript, "[data-weg-hinweis='partnerin']", true);
            pruefeSichtbarkeit(pageOhneJavaScript, "[data-weg-hinweis='anderswo']", true);
            assertThat(pageOhneJavaScript.locator("article[data-zielgruppe='VERSICHERTE']").isVisible()).isTrue();
            pruefeSichtbarkeit(pageOhneJavaScript, "[data-weg-nur='partnerin']", true);

            pageOhneJavaScript.locator("#beratung-vorname").fill("Beispiel");
            pageOhneJavaScript.locator("#beratung-nachname").fill("Mitglied");
            pageOhneJavaScript.locator("#beratung-telefon").fill("000 000 00 00");
            pageOhneJavaScript.locator("#beratung-einwilligung")
                    .check(new com.microsoft.playwright.Locator.CheckOptions().setForce(true));
            pageOhneJavaScript.locator("#beratungsformular button[type=submit]").click();
            pageOhneJavaScript.locator(".vorteilsseite-beratung-erfolg").waitFor();
            assertThat(pageOhneJavaScript.locator(".vorteilsseite-beratung-erfolg").isVisible()).isTrue();
        }
    }

    @Test
    @DisplayName("Die Weiche und das Beratungsformular sind mit sichtbarem Tastaturfokus bedienbar")
    void weicheUndBeratungSindMitDerTastaturBedienbar() {
        try (BrowserContext tastaturKontext = browser.newContext();
             Page page = tastaturKontext.newPage()) {
            page.navigate("http://localhost:" + port + dynamischeVorteilsseitePfad);

            fokussiereMitTab(page, "[data-weg-waehlen='partnerin']");
            pruefeFokusSichtbar(page, "[data-weg-waehlen='partnerin']");
            page.keyboard().press("Enter");
            assertThat(page.locator("[data-weg-waehlen='partnerin']").getAttribute("aria-pressed"))
                    .isEqualTo("true");

            page.keyboard().press("Tab");
            assertThat((Boolean) page.locator("[data-weg-waehlen='anderswo']")
                    .evaluate("element => element === document.activeElement")).isTrue();
            pruefeFokusSichtbar(page, "[data-weg-waehlen='anderswo']");
            page.keyboard().press("Enter");
            assertThat(page.locator("[data-weg-waehlen='anderswo']").getAttribute("aria-pressed"))
                    .isEqualTo("true");

            for (String selector : List.of(
                    "#beratung-vorname", "#beratung-nachname", "#beratung-telefon",
                    "#beratung-email", "#beratung-einwilligung",
                    "#beratungsformular button[type=submit]")) {
                fokussiereMitTab(page, selector);
                pruefeFokusSichtbar(page, selector);
            }
        }
    }

    @Test
    @DisplayName("Öffentliche Vorteilsseiten funktionieren bei 320 CSS-Pixeln ohne horizontalen Bildlauf")
    void oeffentlicheSeitenFliessenBei320PixelnUm() {
        for (String pfad : List.of(dynamischeVorteilsseitePfad, "/kunde/")) {
            for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
                try (BrowserContext handy = browser.newContext(new Browser.NewContextOptions()
                        .setViewportSize(320, 800)
                        .setColorScheme(farbschema))) {
                    try (Page page = handy.newPage()) {
                        page.navigate("http://localhost:" + port + pfad);
                        assertThat((Boolean) page.evaluate(
                                "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
                                .as("%s darf bei 320 px und %s nicht horizontal scrollen", pfad, farbschema)
                                .isTrue();
                        pruefeAxe(page, pfad + "-320px-" + farbschema.name());
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("Bestätigung und Widerruf sind in allen Farbschemata und per Tastatur zugänglich")
    void beratungUndWiderrufSindPerTastaturZugaenglich() {
        try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                     .setViewportSize(360, 800));
             Page page = kontext.newPage()) {
            page.navigate("http://localhost:" + port + dynamischeVorteilsseitePfad);
            page.locator("#beratung-vorname").fill("Beispiel");
            page.locator("#beratung-nachname").fill("Mitglied");
            page.locator("#beratung-telefon").fill("000 000 00 00");
            page.locator("#beratung-einwilligung").check();
            fokussiereMitTab(page, "#beratungsformular button[type=submit]");
            pruefeFokusSichtbar(page, "#beratungsformular button[type=submit]");
            page.keyboard().press("Enter");
            page.locator(".vorteilsseite-beratung-erfolg").waitFor();
            assertThat(page.locator(".vorteilsseite-beratung-erfolg").isVisible()).isTrue();
            String widerrufsLink = page.locator(".vorteilsseite-beratung-erfolg a").getAttribute("href");
            assertThat(java.net.URI.create(widerrufsLink).isAbsolute()).isTrue();
            assertThat(page.locator(".vorteilsseite-beratung-erfolg a")
                    .evaluate("element => getComputedStyle(element).overflowWrap"))
                    .isEqualTo("anywhere");
            assertThat((Boolean) page.evaluate(
                    "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
                    .as("Der vollständige Widerrufslink darf bei 360 px nicht überlaufen")
                    .isTrue();
            pruefeOeffentlichenZustand(page, dynamischeVorteilsseitePfad + "-bestaetigung");

            fokussiereMitTab(page, ".vorteilsseite-beratung-erfolg a");
            pruefeFokusSichtbar(page, ".vorteilsseite-beratung-erfolg a");
            page.keyboard().press("Enter");
            page.locator("form button[type=submit]").waitFor();
            String widerrufPfad = java.net.URI.create(page.url()).getPath();
            pruefeOeffentlichenZustand(page, widerrufPfad + "-formular");

            fokussiereMitTab(page, "form button[type=submit]");
            pruefeFokusSichtbar(page, "form button[type=submit]");
            page.keyboard().press("Enter");
            page.locator("[role=status]").waitFor();
            assertThat(page.locator("[role=status]").isVisible()).isTrue();
            pruefeOeffentlichenZustand(page, widerrufPfad + "-ergebnis");
        }
    }

    @Test
    @DisplayName("A11Y-21: Home / hat in hellem und dunklem Farbschema sichtbare Karten und neutrale Rubrik")
    void homeFarbenHellUndDunkel() {
        pruefeHomeFarben(ColorScheme.LIGHT);
        pruefeHomeFarben(ColorScheme.DARK);
        pruefeSponsorFarben(ColorScheme.LIGHT);
        pruefeSponsorFarben(ColorScheme.DARK);
    }

    @Test
    @DisplayName("Der Anmeldebereich hebt sich in hell und dunkel vom normalen Band ab")
    void anmeldungsbandHatEigenenHintergrund() {
        for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
            try (BrowserContext farbContext = browser.newContext(new Browser.NewContextOptions()
                         .setColorScheme(farbschema));
                 Page page = farbContext.newPage()) {
                page.navigate("http://localhost:" + port + "/");
                Boolean unterschiedlicherHintergrund = (Boolean) page.evaluate(
                        "() => {"
                                + "const normal = document.createElement('section');"
                                + "normal.className = 'band';"
                                + "document.body.append(normal);"
                                + "const normalFarbe = getComputedStyle(normal).backgroundColor;"
                                + "const anmeldenFarbe = getComputedStyle(document.querySelector('#anmelden'))"
                                + ".backgroundColor;"
                                + "normal.remove();"
                                + "return anmeldenFarbe !== normalFarbe;"
                                + "}");

                assertThat(unterschiedlicherHintergrund)
                        .as("Der Anmeldebereich unterscheidet sich bei %s vom normalen Band", farbschema)
                        .isTrue();
            }
        }
    }

    @Test
    @DisplayName("A11Y-19: Home / auf dem Handy ist im hellen Farbschema zugänglich und ohne horizontalen Bildlauf")
    void homeHandyHell() {
        pruefeHomeAmHandy(ColorScheme.LIGHT);
    }

    @Test
    @DisplayName("A11Y-20: Home / auf dem Handy ist im dunklen Farbschema zugänglich und ohne horizontalen Bildlauf")
    void homeHandyDunkel() {
        pruefeHomeAmHandy(ColorScheme.DARK);
    }

    @Test
    @DisplayName("Anmelden bleibt auf der Startseite bei 360 px ohne JavaScript sichtbar und per Tastatur erreichbar")
    void homeAnmeldenIstAmHandySichtbarUndMitTastaturErreichbar() {
        try (BrowserContext handy = browser.newContext(new Browser.NewContextOptions()
                     .setViewportSize(360, 800)
                     .setJavaScriptEnabled(false));
             Page page = handy.newPage()) {
            page.navigate("http://localhost:" + port + "/");
            var anmelden = page.locator(".site-nav a[href=\"#anmelden\"]");

            assertThat(anmelden.isVisible()).isTrue();
            assertThat((Boolean) page.evaluate(
                    "() => {"
                            + "const link = document.querySelector('.site-nav a[href=\"#anmelden\"]');"
                            + "const bounds = link.getBoundingClientRect();"
                            + "return bounds.left >= 0 && bounds.right <= window.innerWidth;"
                            + "}"))
                    .isTrue();

            for (int schritt = 0; schritt < 80; schritt++) {
                if ((Boolean) anmelden.evaluate("element => element === document.activeElement")) {
                    break;
                }
                page.keyboard().press("Tab");
            }
            assertThat((Boolean) anmelden.evaluate("element => element === document.activeElement"))
                    .isTrue();
        }
    }

    @Test
    @DisplayName("A11Y-23: /sponsoren am Handy im hellen Farbschema ist zugänglich")
    void sponsorenHandyHell() {
        pruefeOeffentlicheSeiteAmHandy("/sponsoren", ColorScheme.LIGHT);
    }

    @Test
    @DisplayName("A11Y-24: /sponsoren am Handy im dunklen Farbschema ist zugänglich")
    void sponsorenHandyDunkel() {
        pruefeOeffentlicheSeiteAmHandy("/sponsoren", ColorScheme.DARK);
    }

    @Test
    @DisplayName("Die Erklärungsboxen lassen sich mit der Tastatur öffnen")
    void erklaerungsboxenSindMitDerTastaturBedienbar() {
        try (Page page = context.newPage()) {
            for (String pfad : List.of("/", "/sponsoren")) {
                page.navigate("http://localhost:" + port + pfad);
                var details = page.locator(".explanation").first();
                var summary = details.locator("summary");

                assertThat((Boolean) details.evaluate("element => element.open")).isFalse();
                summary.focus();
                page.keyboard().press("Enter");
                assertThat((Boolean) details.evaluate("element => element.open")).isTrue();
            }
        }
    }

    @Test
    @DisplayName("A11Y-02: /login hat keine kritischen WCAG-Verstösse")
    void login() {
        pruefeSeite("/login");
    }

    @Test
    @DisplayName("Abgelaufene Anmeldung lädt das Formular am Handy mit neuem Token erneut")
    void abgelaufeneAnmeldeseiteErlaubtErneuteAnmeldung() {
        try (BrowserContext abgelaufeneSitzung = browser.newContext(new Browser.NewContextOptions()
                     .setViewportSize(360, 800));
             Page page = abgelaufeneSitzung.newPage()) {
            page.navigate("http://localhost:" + port + "/login");
            page.locator("#username").fill("dev@sponsorplatz.ch");
            page.locator("#password").fill("dev");

            abgelaufeneSitzung.clearCookies();
            page.locator("button[type=submit]").first().click();
            page.waitForURL("**/login?abgelaufen");

            assertThat(page.locator(".app-meldung.info[role=status]").innerText())
                    .isEqualTo("Die Seite war abgelaufen, bitte nochmals anmelden.");
            pruefeAxe(page, "/login-abgelaufen-360");
            page.screenshot(new Page.ScreenshotOptions()
                    .setPath(Path.of("target/login-abgelaufen-360.png"))
                    .setType(ScreenshotType.PNG)
                    .setFullPage(true));

            for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
                for (int breite : List.of(360, 1280)) {
                    if (breite == 360 && farbschema == ColorScheme.LIGHT) {
                        continue;
                    }
                    try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                                 .setViewportSize(breite, 800)
                                 .setColorScheme(farbschema));
                         Page pruefseite = kontext.newPage()) {
                        pruefseite.navigate("http://localhost:" + port + "/login?abgelaufen");
                        assertThat((Boolean) pruefseite.evaluate(
                                "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
                                .as("Die abgelaufene Anmeldeseite darf bei %d px und %s nicht überlaufen",
                                        breite, farbschema)
                                .isTrue();
                        pruefeAxe(pruefseite, "/login-abgelaufen-" + breite + "-" + farbschema.name());
                    }
                }
            }

            page.locator("#username").fill("dev@sponsorplatz.ch");
            page.locator("#password").fill("dev");
            page.locator("button[type=submit]").first().click();
            page.waitForURL("**/dashboard");
            assertThat(page.url()).endsWith("/dashboard");
        }
    }

    @Test
    @DisplayName("Bestätigungsformular, Fehlerfall und Login sind auf Handy und Desktop zugänglich")
    void bestaetigungsformularUndLoginSindAufHandyUndDesktopZugaenglich() {
        for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
            for (int breite : List.of(360, 1280)) {
                try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                             .setViewportSize(breite, 800)
                             .setColorScheme(farbschema));
                     Page page = kontext.newPage()) {
                    page.navigate("http://localhost:" + port + "/verifizieren");
                    assertThat(page.locator("label[for=email]").isVisible()).isTrue();
                    assertThat(page.locator("form[method=post][action='/verifizieren']").count()).isEqualTo(1);
                    pruefeAxe(page, "/verifizieren-formular-" + breite + "-" + farbschema.name());
                    assertKeinHorizontalesScrollen(page, breite, farbschema, "Bestätigungsformular");

                    page.navigate("http://localhost:" + port + "/verifizieren?token=unbekannt");
                    assertThat(page.locator("[role=alert]").innerText())
                            .contains("Bestätigungslink ist ungültig");
                    assertThat(page.locator("label[for=email]").isVisible()).isTrue();
                    pruefeAxe(page, "/verifizieren-fehler-" + breite + "-" + farbschema.name());
                    assertKeinHorizontalesScrollen(page, breite, farbschema, "Bestätigungsfehler");

                    page.navigate("http://localhost:" + port + "/login?error");
                    assertThat(page.locator("a[href='/verifizieren']").isVisible()).isTrue();
                    pruefeAxe(page, "/login-bestaetigungslink-" + breite + "-" + farbschema.name());
                    assertKeinHorizontalesScrollen(page, breite, farbschema, "Login");
                }
            }
        }
    }

    private void assertKeinHorizontalesScrollen(Page page, int breite, ColorScheme farbschema, String seite) {
        assertThat((Boolean) page.evaluate(
                "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
                .as("%s darf bei %d px und %s nicht horizontal scrollen", seite, breite, farbschema)
                .isTrue();
    }

    @Test
    @DisplayName("A11Y-03: /kontakt hat keine kritischen WCAG-Verstösse")
    void kontakt() {
        pruefeSeite("/kontakt");
    }

    @Test
    @DisplayName("A11Y-12: /pilot hat keine kritischen WCAG-Verstösse")
    void pilot() {
        pruefeSeite("/pilot");
    }

    @Test
    @DisplayName("/pilot bleibt bei 360 und 1280 px in hell und dunkel ohne Überlauf und axe-Befund")
    void pilotIstResponsivUndZugaenglich() {
        for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
            try (BrowserContext pilotContext = browser.newContext(new Browser.NewContextOptions()
                         .setViewportSize(360, 800)
                         .setColorScheme(farbschema)
                         .setReducedMotion(ReducedMotion.REDUCE));
                 Page page = pilotContext.newPage()) {
                page.navigate("http://localhost:" + port + "/pilot");
                pruefePilotOeffentlichenZustand(page, "/pilot", farbschema);
            }
        }
    }

    @Test
    @DisplayName("/pilot sendet Server-Validierungsfehler auch ohne JavaScript zurück")
    void pilotFormularUndFehlerfunktionierenOhneJavaScript() {
        try (BrowserContext ohneJavaScript = browser.newContext(
                     new Browser.NewContextOptions()
                             .setJavaScriptEnabled(false)
                             .setReducedMotion(ReducedMotion.REDUCE));
             Page page = ohneJavaScript.newPage()) {
            page.navigate("http://localhost:" + port + "/pilot");
            page.locator("#organisationsName").fill("Beispielverein");
            page.locator("#bereich").selectOption("BALLSPORT");
            page.locator("#plz").fill("8000");
            page.locator("#ort").fill("Beispielort");
            page.locator("#mitgliederzahl").fill("keine Zahl");
            page.locator("#vorname").fill("Beispiel");
            page.locator("#nachname").fill("Kontakt");
            page.locator("#email").fill("pilot-ohne-js@example.test");
            page.locator("#einwilligung").check();
            page.locator("form button[type=submit]").click();

            assertThat(page.locator(".error-summary").isVisible()).isTrue();
            assertThat(page.locator("#mitgliederzahl").inputValue()).isEqualTo("keine Zahl");
            assertThat(page.locator(".error").count()).isGreaterThan(0);
        }
    }

    @Test
    @DisplayName("A11Y-13: /pilot/bestaetigung hat keine kritischen WCAG-Verstösse")
    void pilotBestaetigung() {
        pruefeSeite("/pilot/bestaetigung");
    }

    @Test
    @DisplayName("Öffentliche Auth- und Fehlerseiten sind ohne Anmeldung zugänglich und am Handy überlauffrei")
    void weitereOeffentlicheSeitenSindOhneAnmeldungZugaenglich() {
        for (String pfad : List.of(
                "/registrieren",
                "/passwort-vergessen",
                "/passwort-reset?token=ungueltig",
                "/verifizieren?token=ungueltig",
                "/einladung/annehmen?token=" + UUID.randomUUID(),
                "/vereine/verein-fuer-a11y-nicht-vorhanden",
                vereinsprofilPfad)) {
            pruefeSeite(pfad);
            pruefeOeffentlicheSeiteAmHandy(pfad, ColorScheme.LIGHT);
        }
    }

    @Test
    @DisplayName("Die Zugänglichkeitsprüfung erreicht /login/2fa nach einem echten zweiten Anmeldeschritt")
    void zweiteFaktorAnmeldeseiteIstZugaenglich() {
        try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                     .setViewportSize(360, 800));
             Page page = kontext.newPage()) {
            page.navigate("http://localhost:" + port + "/login");
            page.locator("#username").fill(a11yZweiFaktorKonto.getEmail());
            page.locator("#password").fill("A11y-Test-Passwort-2026!");
            page.locator("form button[type=submit]").first().click();
            page.waitForURL("**/login/2fa");

            assertThat(page.locator("#code").isVisible()).isTrue();
            assertThat(page.url()).endsWith("/login/2fa");
            pruefeAxe(page, "/login/2fa-mit-zweitem-faktor");
        }
    }

    @Test
    @DisplayName("Widerrufsseite ist öffentlich, enthält keine Kontaktdaten und ist zugänglich")
    void widerrufsseite() {
        String pfad = "/widerruf/" + "a".repeat(43);
        pruefeSeite(pfad);
        pruefeOeffentlicheSeiteAmHandy(pfad, ColorScheme.LIGHT);
        pruefeOeffentlicheSeiteAmHandy(pfad, ColorScheme.DARK);
    }

    @Test
    @DisplayName("Kontaktliste ist für Mitglieder auf Desktop und Handy hell und dunkel zugänglich")
    void kontaktlisteDesktopUndHandyHellUndDunkel() {
        pruefeAuthSeiteMitFarbschema(leadListePfad, ColorScheme.LIGHT, leadAuthContext);
        pruefeAuthSeiteMitFarbschema(leadListePfad, ColorScheme.DARK, leadAuthContext);
        pruefeAuthSeiteAmHandyOhneHorizontalScrollen(leadListePfad, ColorScheme.LIGHT, leadAuthContext);
        pruefeAuthSeiteAmHandyOhneHorizontalScrollen(leadListePfad, ColorScheme.DARK, leadAuthContext);
    }

    @Test
    @DisplayName("Einladungsformular und -liste sind auf Handy und Desktop hell und dunkel zugänglich")
    void einladungenDesktopUndHandyHellUndDunkel() {
        for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
            pruefeAuthSeiteMitFarbschema(PILOT_EINLADUNGEN_PFAD, farbschema, leadAuthContext);
            pruefeAuthSeiteAmHandyOhneHorizontalScrollen(
                    PILOT_EINLADUNGEN_PFAD, farbschema, leadAuthContext);
        }
    }

    @Test
    @DisplayName("Einladungsformular und -liste funktionieren ohne JavaScript")
    void einladungenFunktionierenOhneJavaScript() {
        try (BrowserContext ohneJavaScript = browser.newContext(
                     new Browser.NewContextOptions().setJavaScriptEnabled(false));
             Page page = ohneJavaScript.newPage()) {
            ohneJavaScript.addCookies(leadAuthContext.cookies());
            page.navigate("http://localhost:" + port + PILOT_EINLADUNGEN_PFAD);
            assertThat(page.locator("#vereinsName").isVisible()).isTrue();
            assertThat(page.locator("#email").isVisible()).isTrue();
            assertThat(page.locator(
                    "section[aria-labelledby=einladung-erstellen] button[type=submit]").isVisible()).isTrue();
            assertThat(page.locator("#einladungen-titel").innerText()).contains("Einladungen");
        }
    }

    @Test
    @DisplayName("Paketsuche ist am Handy und Desktop hell und dunkel zugänglich")
    void paketsucheDesktopUndHandyHellUndDunkel() {
        for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
            pruefeAuthSeiteMitFarbschema("/paketsuche", farbschema, leadAuthContext);
            pruefeAuthSeiteAmHandyOhneHorizontalScrollen("/paketsuche", farbschema, leadAuthContext);
        }
    }

    @Test
    @DisplayName("Paket-Anfrageformular ist auf Handy und Desktop hell und dunkel zugänglich")
    void paketAnfrageformularHandyUndDesktopHellUndDunkel() {
        for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
            pruefeAuthSeiteMitFarbschema(anfrageFormPfad, farbschema, leadAuthContext);
            pruefeAuthSeiteAmHandyOhneHorizontalScrollen(anfrageFormPfad, farbschema, leadAuthContext);
        }
    }

    @Test
    @DisplayName("A11Y-14: /pilot am Handy im hellen Farbschema ist zugänglich")
    void pilotHandyHell() {
        pruefePilotAmHandy(ColorScheme.LIGHT);
    }

    @Test
    @DisplayName("A11Y-15: /pilot am Handy im dunklen Farbschema ist zugänglich")
    void pilotHandyDunkel() {
        pruefePilotAmHandy(ColorScheme.DARK);
    }

    @Test
    @DisplayName("A11Y-04: /impressum hat keine kritischen WCAG-Verstösse")
    void impressum() {
        pruefeSeite("/impressum");
    }

    @Test
    @DisplayName("A11Y-05: /datenschutz hat keine kritischen WCAG-Verstösse")
    void datenschutz() {
        pruefeSeite("/datenschutz");
    }

    @Test
    @DisplayName("A11Y-06: /agb hat keine kritischen WCAG-Verstösse")
    void agb() {
        pruefeSeite("/agb");
    }

    @Test
    @DisplayName("Rechtsseiten, Kontakt und Pilotbestätigung sind bei 360 und 1280 px hell und dunkel überlauffrei")
    void rechtsseitenUndKontaktSindAufHandyUndDesktopHellUndDunkelUeberlauffrei() {
        List<String> pfade = List.of(
                "/impressum", "/datenschutz", "/agb", "/kontakt", "/pilot/bestaetigung");
        for (String pfad : pfade) {
            for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
                for (int breite : List.of(360, 1280)) {
                    pruefeOeffentlicheSeiteOhneHorizontalenUeberlauf(pfad, breite, farbschema);
                }
            }
        }
    }

    @Test
    @DisplayName("Kontakt übernimmt das Systemfarbschema")
    void kontaktUebernimmtSystemfarbschema() {
        String helleHintergrundfarbe = bodyHintergrundfarbe("/kontakt", ColorScheme.LIGHT);
        String dunkleHintergrundfarbe = bodyHintergrundfarbe("/kontakt", ColorScheme.DARK);
        assertThat(dunkleHintergrundfarbe).isNotEqualTo(helleHintergrundfarbe);
    }

    @Test
    @DisplayName("Rechtsseiten übernehmen den dunklen Systemmodus")
    void rechtsseitenFolgenDemSystemfarbschema() {
        for (String pfad : List.of("/impressum", "/datenschutz", "/agb")) {
            String helleHintergrundfarbe = bodyHintergrundfarbe(pfad, ColorScheme.LIGHT);
            String dunkleHintergrundfarbe = bodyHintergrundfarbe(pfad, ColorScheme.DARK);
            assertThat(dunkleHintergrundfarbe).isNotEqualTo(helleHintergrundfarbe);
        }
    }

    @Test
    @DisplayName("Pilot- und Drosselungsseiten übernehmen Systemfarbschema und Farbschema-Knopf")
    void pilotUndDrosselungsseitenFolgenDemFarbschema() {
        for (String pfad : List.of("/pilot", "/pilot/bestaetigung")) {
            try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                         .setColorScheme(ColorScheme.DARK));
                 Page page = kontext.newPage()) {
                page.navigate("http://localhost:" + port + pfad);
                pruefeSystemUndKnopfWirken(page, pfad);
            }
        }
        pruefeDrosselungsseiteMitFarbschemaKnopf();
    }

    @Test
    @DisplayName("Kopfzeile bleibt bei 360 px einzeilig und der Farbschema-Knopf steht mit Abstand")
    void kopfzeileBleibtBei360PixelnEinzeilig() {
        for (String pfad : List.of("/pilot", dynamischeVorteilsseitePfad)) {
            try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                         .setViewportSize(360, 800));
                 Page page = kontext.newPage()) {
                page.navigate("http://localhost:" + port + pfad);
                assertThat((Boolean) page.evaluate("""
                        () => {
                          const brand = document.querySelector('.header-inner .brand').getBoundingClientRect();
                          const nav = document.querySelector('.header-inner .site-nav').getBoundingClientRect();
                          const button = document.querySelector('.header-inner .theme-btn').getBoundingClientRect();
                          return brand.bottom > nav.top && brand.top < nav.bottom
                            && brand.bottom > button.top && brand.top < button.bottom
                            && button.left - brand.right >= 8
                            && nav.right <= button.left;
                        }
                        """))
                        .as("Die öffentliche Kopfzeile auf %s bleibt einzeilig und mit Abstand", pfad)
                        .isTrue();
            }
        }

        try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                     .setViewportSize(360, 800));
             Page page = kontext.newPage()) {
            page.navigate("http://localhost:" + port + "/login");
            assertThat((Boolean) page.evaluate("""
                    () => {
                      const logo = document.querySelector('.public-logo').getBoundingClientRect();
                      const nav = document.querySelector('.public-nav').getBoundingClientRect();
                      return logo.bottom > nav.top && logo.top < nav.bottom
                        && [...document.querySelectorAll('.public-nav a')].every(link =>
                          logo.bottom > link.getBoundingClientRect().top
                            && logo.top < link.getBoundingClientRect().bottom);
                    }
                    """))
                    .as("Die Anmeldekopfzeile bleibt bei 360 px einzeilig")
                    .isTrue();
        }
    }

    // ── Phase 13.1 — Auth-pflichtige Seiten (Backlog-V40) ─────────────

    @Test
    @DisplayName("A11Y-07: /dashboard (auth) hat keine kritischen WCAG-Verstösse")
    void dashboard() {
        pruefeAuthSeite("/dashboard");
    }

    @Test
    @DisplayName("A11Y-29: Angemeldete Bereiche sind bei 360 und 1280 px hell und dunkel zugänglich")
    void angemeldeteBereicheSindResponsiveUndZugaenglich() {
        List<String> pfade = List.of(
                "/dashboard",
                "/admin",
                "/admin/benutzer",
                "/admin/system",
                "/admin/mail-einstellungen");
        for (String pfad : pfade) {
            for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
                for (int breite : List.of(1280, 360)) {
                    pruefeAngemeldeteSeite(pfad, breite, farbschema);
                }
            }
        }
    }

    @Test
    @DisplayName("Organisationen, Projekte und Dashboard scrollen bei 360 px nicht seitlich")
    void angemeldeteListenUndDashboardSindBei360PixelnUeberlauffrei() {
        for (String pfad : List.of("/organisationen", "/meine-projekte", "/dashboard")) {
            for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
                try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                        .setViewportSize(360, 800)
                        .setColorScheme(farbschema))) {
                    kontext.addCookies(authContext.cookies());
                    try (Page page = kontext.newPage()) {
                        page.navigate("http://localhost:" + port + pfad);
                        page.waitForLoadState(LoadState.NETWORKIDLE);
                        assertThat((Boolean) page.evaluate(
                                "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
                                .as("%s darf bei 360 px und %s nicht seitlich scrollen",
                                        pfad, farbschema)
                                .isTrue();
                        if (!pfad.equals("/dashboard")) {
                            assertThat(page.locator("table").count())
                                    .as("%s enthält eine Liste als Tabelle", pfad)
                                    .isPositive();
                            assertThat((Boolean) page.locator("table").first().evaluate(
                                    "table => table.parentElement.classList.contains('app-table-scroll')"))
                                    .as("Die Tabelle von %s scrollt in ihrem eigenen Rahmen", pfad)
                                    .isTrue();
                        }
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("Der Farbschalter bleibt in allen vier Sprachen verständlich")
    void farbschalterIstInAllenSprachenBeschriftet() {
        Map<String, List<String>> texte = Map.of(
                "de", List.of("Farbschema wechseln", "Automatisch", "Hell", "Dunkel"),
                "fr", List.of("Changer le thème", "Automatique", "Clair", "Sombre"),
                "it", List.of("Cambia tema", "Automatico", "Chiaro", "Scuro"),
                "en", List.of("Change colour scheme", "Automatic", "Light", "Dark"));
        for (var eintrag : texte.entrySet()) {
            try (BrowserContext kontext = browser.newContext()) {
                kontext.addCookies(authContext.cookies());
                try (Page page = kontext.newPage()) {
                    page.navigate("http://localhost:" + port + "/dashboard?lang=" + eintrag.getKey(),
                            new Page.NavigateOptions().setWaitUntil(WaitUntilState.NETWORKIDLE));
                    var schalter = page.locator("#theme-toggle");
                    assertThat(schalter.getAttribute("aria-label"))
                            .isEqualTo(eintrag.getValue().get(0) + ": " + eintrag.getValue().get(1));
                    for (int zustand = 2; zustand < eintrag.getValue().size(); zustand++) {
                        schalter.click();
                        assertThat(schalter.getAttribute("aria-label"))
                                .isEqualTo(eintrag.getValue().get(0) + ": " + eintrag.getValue().get(zustand));
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("Angemeldete Ansichten bleiben auf Handy und Desktop ohne horizontalen Seitenüberlauf")
    void angemeldeteAnsichtenBleibenAufHandyUndDesktopUeberlauffrei() {
        for (String pfad : List.of("/organisationen", "/meine-projekte", "/dashboard", "/admin/benutzer")) {
            for (int breite : List.of(360, 1280)) {
                for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
                    try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                            .setViewportSize(breite, 900)
                            .setColorScheme(farbschema))) {
                        kontext.addCookies(authContext.cookies());
                        try (Page page = kontext.newPage()) {
                            page.navigate("http://localhost:" + port + pfad,
                                    new Page.NavigateOptions().setWaitUntil(WaitUntilState.NETWORKIDLE));
                            assertThat((Boolean) page.evaluate(
                                    "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
                                    .as("%s darf bei %d px im Schema %s nicht horizontal überlaufen",
                                            pfad, breite, farbschema)
                                    .isTrue();
                        }
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("Der anonyme Farbschalter bleibt kompakt; interne Engagementlisten bleiben geschützt")
    void anonymerFarbschalterIstKompaktUndInterneEngagementlisteGeschuetzt() {
        for (int breite : List.of(360, 1280)) {
            try (BrowserContext kontext = browser.newContext(
                    new Browser.NewContextOptions().setViewportSize(breite, 900));
                 Page page = kontext.newPage()) {
                var internesEngagement = page.navigate(
                        "http://localhost:" + port + engagementPfade.get(0),
                        new Page.NavigateOptions().setWaitUntil(WaitUntilState.NETWORKIDLE));
                assertThat(internesEngagement.status())
                        .as("Die organisationsinterne Engagementliste bleibt ohne Anmeldung verborgen")
                        .isEqualTo(404);

                page.navigate("http://localhost:" + port + vereinsprofilPfad,
                        new Page.NavigateOptions().setWaitUntil(WaitUntilState.NETWORKIDLE));
                assertThat(page.url()).endsWith(vereinsprofilPfad);
                assertThat((Boolean) page.locator("#theme-toggle").evaluate("""
                        button => [...button.querySelectorAll(".t-text")].length === 2
                            && [...button.querySelectorAll(".t-text")].every(label => {
                                const stil = getComputedStyle(label);
                                return stil.position === "absolute" && stil.width === "1px"
                                    && stil.clipPath.includes("inset");
                            })
                        """))
                        .as("Der anonyme Farbschalter bleibt bei %d px ein kompaktes Symbol", breite)
                        .isTrue();
            }
        }
    }

    @Test
    @DisplayName("Admin-Navigation bleibt auf 360 px kompakt und zeigt den aktiven Eintrag")
    void adminNavigationBleibtAufHandyKompaktUndZeigtAktivenEintrag() {
        try (BrowserContext kontext = browser.newContext(
                new Browser.NewContextOptions().setViewportSize(360, 900))) {
            kontext.addCookies(authContext.cookies());
            try (Page page = kontext.newPage()) {
                page.navigate("http://localhost:" + port + "/admin/benutzer",
                        new Page.NavigateOptions().setWaitUntil(WaitUntilState.NETWORKIDLE));

                double navigationshoehe = (Double) page.locator(".dash-nav")
                        .evaluate("navigation => navigation.getBoundingClientRect().height");
                assertThat(navigationshoehe)
                        .as("Die waagrechte Navigation bleibt kompakt")
                        .isLessThanOrEqualTo(52);
                assertThat((Boolean) page.locator(".dash-nav").evaluate("""
                        navigation => {
                            const aktiv = navigation.querySelector(".dash-nav-item.aktiv");
                            if (!aktiv) return false;
                            const navRand = navigation.getBoundingClientRect();
                            const aktivRand = aktiv.getBoundingClientRect();
                            return aktivRand.left >= navRand.left && aktivRand.right <= navRand.right;
                        }
                        """))
                        .as("Der aktive Admin-Eintrag ist beim Laden sichtbar")
                        .isTrue();
            }
        }
    }

    @Test
    @DisplayName("A11Y-08: /aufgaben (auth) hat keine kritischen WCAG-Verstösse")
    void aufgaben() {
        pruefeAuthSeite("/aufgaben");
    }

    @Test
    @DisplayName("A11Y-09: /meine-anfragen (auth) hat keine kritischen WCAG-Verstösse")
    void meineAnfragen() {
        pruefeAuthSeite("/meine-anfragen");
    }

    @Test
    @DisplayName("A11Y-10: /einstellungen (auth) hat keine kritischen WCAG-Verstösse")
    void einstellungen() {
        pruefeAuthSeite("/einstellungen");
    }

    @Test
    @DisplayName("Konto-Löschbestätigung und Organisations-Löschauftrag sind auf Handy und Desktop zugänglich")
    void loeschbestaetigungUndLoeschauftragHandyHellUndDunkel() {
        for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
            for (String pfad : List.of("/einstellungen", organisationsLoeschauftragPfad)) {
                pruefeAuthSeiteMitFarbschema(pfad, farbschema);
                pruefeAuthSeiteAmHandy(pfad, farbschema);
            }
        }
    }

    @Test
    @DisplayName("A11Y-16: /admin/regionen (auth) hat keine kritischen WCAG-Verstösse")
    void regionen() {
        pruefeAuthSeite("/admin/regionen");
    }

    @Test
    @DisplayName("A11Y-17: /admin/regionen am Handy im hellen Farbschema ist zugänglich")
    void regionenHandyHell() {
        pruefeAuthSeiteAmHandy("/admin/regionen", ColorScheme.LIGHT);
    }

    @Test
    @DisplayName("A11Y-18: /admin/regionen am Handy im dunklen Farbschema ist zugänglich")
    void regionenHandyDunkel() {
        pruefeAuthSeiteAmHandy("/admin/regionen", ColorScheme.DARK);
    }

    @Test
    @DisplayName("A11Y-25: /admin/pilot-anfragen am Desktop in hellem und dunklem Farbschema ist zugänglich")
    void pilotAnfragenDesktopHellUndDunkel() {
        pruefeAuthSeiteMitFarbschema("/admin/pilot-anfragen", ColorScheme.LIGHT);
        pruefeAuthSeiteMitFarbschema("/admin/pilot-anfragen", ColorScheme.DARK);
    }

    @Test
    @DisplayName("A11Y-26: /admin/pilot-anfragen am Handy im hellen Farbschema ist zugänglich")
    void pilotAnfragenHandyHell() {
        pruefeAuthSeiteAmHandy("/admin/pilot-anfragen", ColorScheme.LIGHT);
    }

    @Test
    @DisplayName("A11Y-27: /admin/pilot-anfragen am Handy im dunklen Farbschema ist zugänglich")
    void pilotAnfragenHandyDunkel() {
        pruefeAuthSeiteAmHandy("/admin/pilot-anfragen", ColorScheme.DARK);
    }

    @Test
    @DisplayName("A11Y: Pilot-Anmeldungsimport ist auf Desktop und Handy zugänglich")
    void pilotAnmeldungsimport() {
        pruefeAuthSeiteMitFarbschema("/admin/pilot-anfragen/import", ColorScheme.LIGHT);
        pruefeAuthSeiteMitFarbschema("/admin/pilot-anfragen/import", ColorScheme.DARK);
        pruefeAuthSeiteAmHandy("/admin/pilot-anfragen/import", ColorScheme.LIGHT);
        pruefeAuthSeiteAmHandy("/admin/pilot-anfragen/import", ColorScheme.DARK);
    }

    @Test
    @DisplayName("A11Y-11: /vertraege-rechnungen (auth) hat keine kritischen WCAG-Verstösse")
    void vertraegeRechnungen() {
        pruefeAuthSeite("/vertraege-rechnungen");
    }

    @Test
    @DisplayName("A11Y-28: Gegenleistungen bearbeiten ist auf Desktop und Handy hell und dunkel zugänglich")
    void gegenleistungenBearbeitenDesktopHandyHellUndDunkel() {
        pruefeAuthSeiteMitFarbschema(gegenleistungBearbeitenPfad, ColorScheme.LIGHT);
        pruefeAuthSeiteMitFarbschema(gegenleistungBearbeitenPfad, ColorScheme.DARK);
        pruefeAuthSeiteAmHandyOhneHorizontalScrollen(gegenleistungBearbeitenPfad, ColorScheme.LIGHT);
        pruefeAuthSeiteAmHandyOhneHorizontalScrollen(gegenleistungBearbeitenPfad, ColorScheme.DARK);
    }

    @Test
    @DisplayName("A11Y-31: Engagementlisten und -details sind auf Handy und Desktop hell und dunkel zugänglich")
    void engagementseitenDesktopHandyHellUndDunkel() {
        for (String pfad : engagementPfade) {
            pruefeAuthSeiteMitFarbschema(pfad, ColorScheme.LIGHT);
            pruefeAuthSeiteMitFarbschema(pfad, ColorScheme.DARK);
            pruefeAuthSeiteAmHandyOhneHorizontalScrollen(pfad, ColorScheme.LIGHT);
            pruefeAuthSeiteAmHandyOhneHorizontalScrollen(pfad, ColorScheme.DARK);
        }
    }

    @Test
    @DisplayName("Regions-Schaufenster und Vereinspflege sind auf Handy und Desktop hell und dunkel zugänglich")
    void regionsSchaufensterUndPflegeHandyUndDesktopHellUndDunkel() {
        for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
            pruefeOeffentlicheSeiteAmDesktop(regionSchaufensterPfad, farbschema);
            pruefeOeffentlicheSeiteAmHandy(regionSchaufensterPfad, farbschema);
            pruefeAuthSeiteMitFarbschema(engagementSchaufensterPflegePfad, farbschema);
            pruefeAuthSeiteAmHandyOhneHorizontalScrollen(
                    engagementSchaufensterPflegePfad, farbschema);
        }
        try (Page page = context.newPage()) {
            page.navigate("http://localhost:" + port + regionSchaufensterPfad);
            assertThat(page.locator("text=Ein sicherer Ort zum Trainieren").isVisible()).isTrue();
            assertThat(page.locator("text=Sichtbarkeit in der Region").isVisible()).isTrue();
            assertThat(page.locator("text=Zugang zu neuen Angeboten").isVisible()).isTrue();
        }
        try (BrowserContext ohneJavaScript = browser.newContext(
                     new Browser.NewContextOptions().setJavaScriptEnabled(false));
             Page page = ohneJavaScript.newPage()) {
            page.navigate("http://localhost:" + port + regionSchaufensterPfad);
            assertThat(page.locator("text=Ein sicherer Ort zum Trainieren").isVisible()).isTrue();
            assertThat(page.locator("text=Zugang zu neuen Angeboten").isVisible()).isTrue();
        }
    }

    @Test
    @DisplayName("Cockpit ist am Handy und Desktop hell und dunkel zugänglich")
    void cockpitDesktopHandyHellUndDunkel() {
        for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
            pruefeAuthSeiteMitFarbschema(cockpitPfad, farbschema, leadAuthContext);
            pruefeAuthSeiteAmHandyOhneHorizontalScrollen(cockpitPfad, farbschema, leadAuthContext);
        }
    }

    @Test
    @DisplayName("A11Y-29: Sponsor-Profil ist auf Desktop und Handy hell und dunkel zugänglich")
    void sponsorProfilDesktopHandyHellUndDunkel() {
        pruefeAuthSeiteMitFarbschema(sponsorArtSeitenPfade.profil(), ColorScheme.LIGHT);
        pruefeAuthSeiteMitFarbschema(sponsorArtSeitenPfade.profil(), ColorScheme.DARK);
        pruefeAuthSeiteAmHandyOhneHorizontalScrollen(sponsorArtSeitenPfade.profil(), ColorScheme.LIGHT);
        pruefeAuthSeiteAmHandyOhneHorizontalScrollen(sponsorArtSeitenPfade.profil(), ColorScheme.DARK);
    }

    @Test
    @DisplayName("A11Y-30: Markenprogramme sind auf Desktop und Handy hell und dunkel zugänglich")
    void markenprogrammeDesktopHandyHellUndDunkel() {
        pruefeAuthSeiteMitFarbschema(sponsorArtSeitenPfade.programme(), ColorScheme.LIGHT);
        pruefeAuthSeiteMitFarbschema(sponsorArtSeitenPfade.programme(), ColorScheme.DARK);
        pruefeAuthSeiteAmHandyOhneHorizontalScrollen(sponsorArtSeitenPfade.programme(), ColorScheme.LIGHT);
        pruefeAuthSeiteAmHandyOhneHorizontalScrollen(sponsorArtSeitenPfade.programme(), ColorScheme.DARK);
    }

    @Test
    @DisplayName("A11Y-31: Markenfreigabe ist auf Desktop und Handy hell und dunkel zugänglich")
    void markenfreigabeDesktopHandyHellUndDunkel() {
        pruefeAuthSeiteMitFarbschema("/admin/marken", ColorScheme.LIGHT);
        pruefeAuthSeiteMitFarbschema("/admin/marken", ColorScheme.DARK);
        pruefeAuthSeiteAmHandyOhneHorizontalScrollen("/admin/marken", ColorScheme.LIGHT);
        pruefeAuthSeiteAmHandyOhneHorizontalScrollen("/admin/marken", ColorScheme.DARK);
    }

    @Test
    @DisplayName("Vereinsprofil und Profilformular sind auf Handy und Desktop hell und dunkel zugänglich")
    void vereinsprofilDesktopHandyHellUndDunkel() {
        for (String pfad : List.of(vereinsprofilPfad, vereinsprofilBearbeitenPfad)) {
            for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
                pruefeAuthSeiteMitFarbschema(pfad, farbschema);
                pruefeAuthSeiteAmHandyOhneHorizontalScrollen(pfad, farbschema);
            }
        }
    }

    @Test
    @DisplayName("Anlassformular ist auf Handy und Desktop hell und dunkel zugänglich")
    void anlassformularDesktopHandyHellUndDunkel() {
        for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
            pruefeAuthSeiteMitFarbschema(anlassPfad, farbschema);
            pruefeAuthSeiteAmHandyOhneHorizontalScrollen(anlassPfad, farbschema);
        }
    }

    @Test
    @DisplayName("Dashboard und Anlassbildformular sind bei 360 und 1280 px barrierefrei")
    void dashboardUndAnlassbildformularDesktopHandyHellUndDunkel() {
        try (Page page = authContext.newPage()) {
            page.navigate("http://localhost:" + port + "/dashboard");
            assertThat(page.locator(".dash-event-image").count()).isGreaterThan(0);
            page.navigate("http://localhost:" + port + anlassBearbeitenPfad);
            assertThat(page.locator(".app-card img[src^='/medien/']").count()).isEqualTo(1);
            assertThat(page.locator(".app-card form button.app-btn-danger").count()).isEqualTo(1);
            page.setViewportSize(1280, 900);
            var ersetzenGross = page.locator(".event-bild-upload-form button").boundingBox();
            var entfernenGross = page.locator(".event-bild-entfernen-form button").boundingBox();
            assertThat(ersetzenGross.width).isLessThan(200);
            assertThat(entfernenGross.width).isLessThan(200);
            assertThat(ersetzenGross.x).isLessThan(entfernenGross.x);
            assertThat(Math.abs(ersetzenGross.y - entfernenGross.y)).isLessThan(2);
            page.setViewportSize(360, 900);
            var ersetzenSchmal = page.locator(".event-bild-upload-form button").boundingBox();
            var entfernenSchmal = page.locator(".event-bild-entfernen-form button").boundingBox();
            assertThat(entfernenSchmal.y).isGreaterThan(ersetzenSchmal.y);
            assertThat(entfernenSchmal.x + entfernenSchmal.width).isLessThanOrEqualTo(360);
        }
        for (String pfad : List.of("/dashboard", anlassBearbeitenPfad)) {
            for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
                pruefeAuthDesktopOhneHorizontalScrollen(pfad, farbschema);
                pruefeAuthSeiteAmHandyOhneHorizontalScrollen(pfad, farbschema);
            }
        }
    }

    @Test
    @DisplayName("Anlass-Seite und Verwaltung sind auf Handy und Desktop hell und dunkel zugänglich")
    void anlassSeiteUndVerwaltungDesktopHandyHellUndDunkel() {
        for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
            pruefeOeffentlicheSeiteAmDesktop(anlassSeitePfad, farbschema);
            pruefeOeffentlicheSeiteAmHandy(anlassSeitePfad, farbschema);
            pruefeAuthSeiteMitFarbschema(anlassSeiteVerwaltungPfad, farbschema);
            pruefeAuthSeiteAmHandyOhneHorizontalScrollen(anlassSeiteVerwaltungPfad, farbschema);
        }
    }

    private void erstelleVereinsprofilPfade() throws IOException {
        String eindeutigkeit = UUID.randomUUID().toString();
        Organisation verein = new Organisation();
        verein.setName("Beispielverein Barrierefreiheit Profil");
        verein.setSlug("beispielverein-a11y-profil-" + eindeutigkeit);
        verein.setTyp(OrgTyp.VEREIN);
        verein.setBranche(Branche.SPORT);
        verein.setSportart(VereinsSportart.BALLSPORT);
        verein.setMitgliederzahl(42);
        verein.setPostleitzahl("8001");
        verein.setOrt("Zürich");
        verein.setStatus(OrgStatus.VERIFIED);
        verein.setBeispiel(true);
        Organisation gespeichert = organisationen.saveAndFlush(verein);

        Event anlass = new Event();
        anlass.setOrg(gespeichert);
        anlass.setName("Beispielanlass Barrierefreiheit");
        anlass.setSlug("beispielanlass-a11y-" + eindeutigkeit);
        anlass.setDatum(LocalDate.now().plusDays(20));
        anlass.setOrt("Zürich");
        anlaesse.saveAndFlush(anlass);
        try (var bild = getClass().getResourceAsStream("/seed/demo-bilder/projekte/turnfest-musterdorf.jpg")) {
            if (bild == null) {
                throw new IllegalStateException("Demo-Anlassbild fehlt im Test-Classpath.");
            }
            medienAssetService.speichereBytes(
                    bild.readAllBytes(), "beispielanlass.jpg", "image/jpeg",
                    EntityTyp.EVENT, anlass.getId(), AssetTyp.COVER);
        }
        var dev = benutzer.findByEmail("dev@sponsorplatz.ch").orElseThrow();
        mitgliedschaften.fuegeHinzu(gespeichert.getId(), dev.getId(), Rolle.ORG_OWNER, null);
        var seite = anlassSeiten.konfiguriere(
                gespeichert.getId(), gespeichert.getSlug(), anlass.getId(),
                true, "Beispielangebote am Stand", null, true);

        vereinsprofilPfad = "/vereine/" + gespeichert.getSlug();
        vereinsprofilBearbeitenPfad = "/organisationen/" + gespeichert.getSlug() + "/bearbeiten";
        anlassPfad = "/organisationen/" + gespeichert.getSlug() + "/events";
        anlassBearbeitenPfad = anlassPfad + "/" + anlass.getId() + "/bearbeiten";
        anlassSeitePfad = "/a/" + seite.kurzlink();
        anlassSeiteVerwaltungPfad = "/organisationen/" + gespeichert.getSlug()
                + "/events/" + anlass.getId() + "/anlass-seite";
    }

    private String erstelleOrganisationsLoeschauftragPfad() {
        var dev = benutzer.findByEmail("dev@sponsorplatz.ch").orElseThrow();
        Organisation verein = new Organisation();
        verein.setName("Beispielverein für Löschauftrag");
        verein.setSlug("a11y-loeschauftrag-" + UUID.randomUUID());
        verein.setTyp(OrgTyp.VEREIN);
        verein.setBranche(Branche.SPORT);
        verein.setStatus(OrgStatus.VERIFIED);
        verein.setBeispiel(true);
        verein = organisationen.saveAndFlush(verein);
        mitgliedschaften.fuegeHinzu(verein.getId(), dev.getId(), Rolle.ORG_OWNER, null);
        return "/organisationen/" + verein.getSlug() + "/loeschauftrag";
    }

    private SponsorArtSeitenPfade erstelleSponsorArtSeitenPfade() {
        UUID adminId = benutzer.findByEmail("dev@sponsorplatz.ch")
                .orElseThrow().getId();
        String eindeutigkeit = UUID.randomUUID().toString();
        Organisation marke = erstelleSponsorOrganisation(
                "Beispielmarke Barrierefreiheit", "beispielmarke-a11y-" + eindeutigkeit);
        sponsorArten.speichereProfil(marke.getSlug(), SponsorArt.MARKE, null, Set.of(), adminId);
        sponsorArten.setzePilotZugang(marke.getId(), true, adminId);
        UUID programmId = sponsorArten.legeProgrammAn(
                marke.getSlug(), "Beispielprogramm", "Beispielbeschreibung", adminId);

        Organisation lokalerPartner = erstelleSponsorOrganisation(
                "Beispielpartner Barrierefreiheit", "beispielpartner-a11y-" + eindeutigkeit);
        sponsorArten.speichereProfil(
                lokalerPartner.getSlug(), SponsorArt.LOKALER_PARTNER, null, Set.of(), adminId);
        sponsorArten.speichereTeilnahmen(lokalerPartner.getSlug(), Set.of(programmId), adminId);
        return new SponsorArtSeitenPfade(
                "/organisationen/" + lokalerPartner.getSlug() + "/sponsorprofil",
                "/marken/" + marke.getSlug() + "/programme");
    }

    private Organisation erstelleSponsorOrganisation(String name, String slug) {
        Organisation organisation = new Organisation();
        organisation.setName(name);
        organisation.setSlug(slug);
        organisation.setTyp(OrgTyp.UNTERNEHMEN);
        organisation.setSponsorBranche(SponsorBranche.VERSICHERUNG);
        organisation.setStatus(OrgStatus.VERIFIED);
        return organisationen.saveAndFlush(organisation);
    }

    private record SponsorArtSeitenPfade(String profil, String programme) {
    }

    private String erstelleDynamischeVorteilsseite() {
        String eindeutigkeit = UUID.randomUUID().toString();
        Organisation verein = new Organisation();
        verein.setName("Turnverein Musterdorf");
        verein.setSlug("vorteilsseite-a11y-verein-" + eindeutigkeit);
        verein.setTyp(OrgTyp.VEREIN);
        verein.setBranche(Branche.SPORT);
        verein.setStatus(OrgStatus.VERIFIED);
        verein.setBeispiel(true);
        Organisation gespeicherterVerein = organisationen.saveAndFlush(verein);

        Organisation partner = new Organisation();
        partner.setName("Muster Agentur");
        partner.setSlug("vorteilsseite-a11y-partner-" + eindeutigkeit);
        partner.setTyp(OrgTyp.UNTERNEHMEN);
        partner.setSponsorBranche(SponsorBranche.ANDERE);
        partner.setStatus(OrgStatus.VERIFIED);
        partner.setBeispiel(true);
        Organisation gespeicherterPartner = organisationen.saveAndFlush(partner);

        UUID seiteId = UUID.randomUUID();
        Instant freigabe = Instant.now();
        Kurzlink kurzlink = new Kurzlink(VorteilsseiteService.BEISPIEL_KURZLINK);
        vorteilsseiten.speichere(new Vorteilsseite(
                seiteId, gespeicherterVerein.getId(), gespeicherterPartner.getId(), kurzlink,
                true, VorteilsseiteStatus.FREIGEGEBEN, freigabe, freigabe,
                "Erster Einlöseschritt\nZweiter Einlöseschritt",
                List.of(
                        new Vorteil(UUID.randomUUID(), seiteId, VorteilArt.RAHMENVERTRAG, "Gemeinsam bewegen",
                                "Ein Beispieltext zum Vereinsalltag.", VorteilZielgruppe.ALLE,
                                "Hinweis bei der Partnerin", "Hinweis für anderswo", null, 0),
                        new Vorteil(UUID.randomUUID(), seiteId, VorteilArt.GUTHABEN_BEITRAG, "Beitragshilfe",
                                "Ein Beispielangebot für Vereinsmitglieder.", VorteilZielgruppe.VERSICHERTE,
                                "Hinweis bei der Partnerin", "Hinweis für anderswo", null, 1),
                        new Vorteil(UUID.randomUUID(), seiteId, VorteilArt.PARTNERBETRIEBE, "Partnerbetriebe",
                                "Angebote bei fiktiven Partnerbetrieben.", VorteilZielgruppe.ALLE,
                                "Hinweis bei der Partnerin", "Hinweis für anderswo", null, 2),
                        new Vorteil(UUID.randomUUID(), seiteId, VorteilArt.AKTION, "Bewegungsaktion",
                                "Eine gemeinsame Beispielaktion.", VorteilZielgruppe.ALLE,
                                "Hinweis bei der Partnerin", "Hinweis für anderswo", null, 3),
                        new Vorteil(UUID.randomUUID(), seiteId, VorteilArt.ANLASS, "Begegnung am Turnfest",
                                "Ein fiktiver Vereinsanlass.", VorteilZielgruppe.ALLE,
                                "Hinweis bei der Partnerin", "Hinweis für anderswo", null, 4))));
        partnerbetriebe.speichere(new Partnerbetrieb(
                UUID.randomUUID(),
                seiteId,
                "Beispielbetrieb",
                "Musterdorf",
                "Ein Beispielvorteil für Vereinsmitglieder.",
                "https://example.test/vorteil",
                null));
        Instant erstelltAm = Instant.now();
        beitraege.speichere(new Beitrag(
                UUID.randomUUID(), seiteId, gespeicherterVerein.getId(),
                "Beispielbeitrag des Vereins", "Ein fiktiver Beitrag für die Vorteilsseite.",
                LocalDate.now(), null, null, erstelltAm, erstelltAm));
        beitraege.speichere(new Beitrag(
                UUID.randomUUID(), seiteId, gespeicherterPartner.getId(),
                "Beispielbeitrag des Partners", "Ein weiterer fiktiver Beispielbeitrag.",
                LocalDate.now().minusDays(1), null, null, erstelltAm, erstelltAm));
        vorteilsseitePflegePfad = "/organisationen/" + gespeicherterPartner.getSlug()
                + "/vorteilsseite/" + kurzlink.wert() + "/pflege";
        vorteilsseiteTeilenPfad = "/organisationen/" + gespeicherterPartner.getSlug()
                + "/vorteilsseite/" + kurzlink.wert() + "/teilen";
        vorteilsseiteReichweitePfad = "/organisationen/" + gespeicherterPartner.getSlug()
                + "/vorteilsseite/" + kurzlink.wert() + "/reichweite";
        return "/v/" + kurzlink.wert();
    }

    private String erstelleGegenleistungBearbeitenPfad() {
        String eindeutigkeit = UUID.randomUUID().toString();
        Organisation verein = new Organisation();
        verein.setName("Beispielverein Barrierefreiheit");
        verein.setSlug("beispielverein-a11y-" + eindeutigkeit);
        verein.setTyp(OrgTyp.VEREIN);
        verein.setBranche(Branche.SPORT);
        verein.setStatus(OrgStatus.VERIFIED);
        Organisation gespeicherterVerein = organisationen.saveAndFlush(verein);
        AppUser admin = benutzer.findByEmail("dev@sponsorplatz.ch").orElseThrow();
        mitgliedschaften.fuegeHinzu(gespeicherterVerein.getId(), admin.getId(), Rolle.ORG_OWNER, null);

        Projekt projekt = new Projekt();
        projekt.setOrg(gespeicherterVerein);
        projekt.setName("Beispielprojekt Barrierefreiheit");
        projekt.setSlug("beispielprojekt-a11y-" + eindeutigkeit);
        Projekt gespeichertesProjekt = projekte.saveAndFlush(projekt);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(gespeichertesProjekt);
        paket.setName("Beispielpaket Barrierefreiheit");
        SponsoringPaket gespeichertesPaket = pakete.saveAndFlush(paket);
        gegenleistungen.speichere(gespeichertesPaket.getId(),
                List.of(new GegenleistungEingabe("stand", 50, "Beispielgäste", "Ein Anlass")));

        return "/organisationen/" + gespeicherterVerein.getSlug() + "/projekte/"
                + gespeichertesProjekt.getSlug() + "/pakete/" + gespeichertesPaket.getId() + "/bearbeiten";
    }

    private List<String> erstelleEngagementPfade() {
        Organisation sponsor = organisationen.findBySlug("muster-versicherung").orElseThrow();
        Organisation verein = new Organisation();
        verein.setName("Beispielverein Barrierefreiheit Engagement");
        verein.setSlug("beispielverein-a11y-engagement-" + UUID.randomUUID());
        verein.setTyp(OrgTyp.VEREIN);
        verein.setBranche(Branche.SPORT);
        verein.setStatus(OrgStatus.VERIFIED);
        verein.setBeispiel(true);
        verein.setPostleitzahl("8000");
        verein = organisationen.saveAndFlush(verein);

        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName("Beispielprojekt Barrierefreiheit Engagement");
        projekt.setSlug("beispielprojekt-a11y-engagement-" + UUID.randomUUID());
        projekt.setSichtbarkeit(Sichtbarkeit.OEFFENTLICH);
        projekt.setStartDatum(LocalDate.now().plusMonths(1));
        projekt.setEndDatum(LocalDate.now().plusMonths(2));
        projekt = projekte.saveAndFlush(projekt);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName("Beispielpaket Barrierefreiheit Engagement");
        paket.setPreisChf(new java.math.BigDecimal("500.00"));
        paket = pakete.saveAndFlush(paket);
        gegenleistungen.speichere(paket.getId(),
                List.of(new GegenleistungEingabe("stand", 50, "Beispielgäste", "Ein Anlass")));
        anfrageFormPfad = "/anfragen/neu?paketId=" + paket.getId();

        var anfrage = anfragen.erstelle(
                paket, sponsor, verein, "Beispielanfrage", "Beispielkontakt", "kontakt@example.test", null);
        anfragen.annehme(anfrage.getId(), "Beispielzusage");
        UUID engagementId = engagements.findeIdsNachAnfragen(List.of(anfrage.getId()))
                .get(anfrage.getId());
        jdbc.update("update engagement set veroeffentlicht = true where id = ?", engagementId);
        Event anlass = new Event();
        anlass.setOrg(verein);
        anlass.setName("Beispielanlass mit Beratungsformular");
        anlass.setSlug("beispielanlass-a11y-kontakt-" + UUID.randomUUID());
        anlass.setDatum(LocalDate.now().plusDays(20));
        anlass.setOrt("Beispielort");
        anlass = anlaesse.saveAndFlush(anlass);
        anlassKontaktPfad = "/a/" + anlassSeiten.konfiguriere(
                verein.getId(), verein.getSlug(), anlass.getId(), true,
                "Beispielangebote am Stand", engagementId, false).kurzlink();
        return List.of(
                "/organisationen/" + verein.getSlug() + "/engagements",
                "/organisationen/" + verein.getSlug() + "/engagements/" + engagementId);
    }

    private String konfiguriereSchaufensterFuerA11y() {
        var admin = benutzer.findByEmail("dev@sponsorplatz.ch").orElseThrow();
        RegionView pilot = regionen.alleRegionen(admin.getId()).stream()
                .filter(region -> region.code().equals("pilot"))
                .findFirst()
                .orElseThrow();
        if (!pilot.freigeschalteteStufen().contains(Stufe.UMFELD)) {
            regionen.schalteStufe(pilot.id(), Stufe.UMFELD, true, admin.getId());
        }
        String engagementPfad = engagementPfade.get(1);
        UUID engagementId = UUID.fromString(engagementPfad.substring(engagementPfad.lastIndexOf('/') + 1));
        jdbc.update("""
                update engagement
                   set veroeffentlicht = true,
                       schaufenster_freigegeben = true,
                       schaufenster_bringt_verein = 'Ein sicherer Ort zum Trainieren',
                       schaufenster_bringt_sponsor = 'Sichtbarkeit in der Region',
                       schaufenster_bringt_mitglieder = 'Zugang zu neuen Angeboten'
                 where id = ?
                """, engagementId);
        return "/regionen/" + pilot.code() + "/schaufenster";
    }

    private void pruefeAuthSeiteMitFarbschema(String pfad, ColorScheme farbschema) {
        pruefeAuthSeiteMitFarbschema(pfad, farbschema, authContext);
    }

    private void pruefeAuthSeiteMitFarbschema(
            String pfad, ColorScheme farbschema, BrowserContext authentifizierterKontext) {
        try (BrowserContext farbContext = browser.newContext(new Browser.NewContextOptions()
                .setColorScheme(farbschema))) {
            farbContext.addCookies(authentifizierterKontext.cookies());
            pruefeMitContext(pfad, farbContext);
        }
    }

    private void pruefeSeite(String pfad) {
        pruefeMitContext(pfad, context);
    }

    private void pruefeSichtbarkeit(Page page, String selector, boolean sichtbar) {
        List<com.microsoft.playwright.Locator> elemente = page.locator(selector).all();
        assertThat(elemente).isNotEmpty()
                .allSatisfy(element -> assertThat(element.isVisible()).isEqualTo(sichtbar));
    }

    private void pruefeAuthSeite(String pfad) {
        pruefeMitContext(pfad, authContext);
    }

    private void pruefeAuthSeiteAmHandy(String pfad, ColorScheme farbschema) {
        try (BrowserContext handy = browser.newContext(new Browser.NewContextOptions()
                .setViewportSize(360, 800)
                .setColorScheme(farbschema))) {
            handy.addCookies(authContext.cookies());
            pruefeMitContext(pfad, handy);
        }
    }

    private void pruefeAuthSeiteAmHandyOhneHorizontalScrollen(String pfad, ColorScheme farbschema) {
        pruefeAuthSeiteAmHandyOhneHorizontalScrollen(pfad, farbschema, authContext);
    }

    private void pruefeAuthSeiteAmHandyOhneHorizontalScrollen(
            String pfad, ColorScheme farbschema, BrowserContext authentifizierterKontext) {
        try (BrowserContext handy = browser.newContext(new Browser.NewContextOptions()
                .setViewportSize(360, 800)
                .setColorScheme(farbschema))) {
            handy.addCookies(authentifizierterKontext.cookies());
            try (Page page = handy.newPage()) {
                page.navigate("http://localhost:" + port + pfad);
                String dimensionen = (String) page.evaluate(
                        "() => JSON.stringify({"
                                + "viewport: document.documentElement.clientWidth,"
                                + "document: document.documentElement.scrollWidth,"
                                + "ueberlauf: [...document.querySelectorAll('body *')]"
                                + ".map(e => ({tag: e.tagName, klasse: e.className,"
                                + " rechts: Math.round(e.getBoundingClientRect().right),"
                                + " links: Math.round(e.getBoundingClientRect().left)}))"
                                + ".filter(e => e.rechts > window.innerWidth || e.links < 0)"
                                + ".sort((a, b) => b.rechts - a.rechts)"
                                + ".slice(0, 15)"
                                + "})");
                assertThat((Boolean) page.evaluate(
                        "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
                        .as("Die Seite %s darf am Handy im Farbschema %s nicht horizontal scrollen (%s)",
                                pfad, farbschema, dimensionen)
                        .isTrue();
            }
            pruefeMitContext(pfad, handy);
        }
    }

    private void pruefeAuthDesktopOhneHorizontalScrollen(String pfad, ColorScheme farbschema) {
        try (BrowserContext desktop = browser.newContext(new Browser.NewContextOptions()
                .setViewportSize(1280, 800)
                .setColorScheme(farbschema))) {
            desktop.addCookies(authContext.cookies());
            try (Page page = desktop.newPage()) {
                page.navigate("http://localhost:" + port + pfad);
                assertThat((Boolean) page.evaluate(
                        "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
                        .as("Die Seite %s darf bei 1280 px im Farbschema %s nicht horizontal scrollen",
                                pfad, farbschema)
                        .isTrue();
            }
            pruefeMitContext(pfad, desktop);
        }
    }

    private void pruefePilotAmHandy(ColorScheme farbschema) {
        try (BrowserContext handy = browser.newContext(new Browser.NewContextOptions()
                .setViewportSize(360, 800)
                .setColorScheme(farbschema))) {
            pruefeMitContext("/pilot", handy);
        }
    }

    private void pruefeHomeAmHandy(ColorScheme farbschema) {
        pruefeOeffentlicheSeiteAmHandy("/", farbschema);
    }

    private void pruefeOeffentlicheSeiteAmHandy(String pfad, ColorScheme farbschema) {
        try (BrowserContext handy = browser.newContext(new Browser.NewContextOptions()
                .setViewportSize(360, 800)
                .setColorScheme(farbschema))) {
            try (Page page = handy.newPage()) {
                page.navigate("http://localhost:" + port + pfad);
                String dimensionen = (String) page.evaluate(
                        "() => JSON.stringify({"
                                + "viewport: document.documentElement.clientWidth,"
                                + "document: document.documentElement.scrollWidth,"
                                + "ueberlauf: [...document.querySelectorAll('body *')]"
                                + ".map(e => ({tag: e.tagName, klasse: e.className,"
                                + " rechts: Math.round(e.getBoundingClientRect().right),"
                                + " links: Math.round(e.getBoundingClientRect().left)}))"
                                + ".filter(e => e.rechts > window.innerWidth || e.links < 0)"
                                + ".slice(0, 10)"
                                + "})");
                assertThat((Boolean) page.evaluate(
                        "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
                        .as("Die Seite %s darf am Handy nicht horizontal scrollen (%s): %s",
                                pfad, farbschema, dimensionen)
                        .isTrue();
            }
            pruefeMitContext(pfad, handy);
        }
    }

    private void pruefeOeffentlicheSeiteAmDesktop(String pfad, ColorScheme farbschema) {
        try (BrowserContext desktop = browser.newContext(new Browser.NewContextOptions()
                .setViewportSize(1280, 800)
                .setColorScheme(farbschema))) {
            pruefeMitContext(pfad, desktop);
        }
    }

    private void pruefeOeffentlicheSeiteOhneHorizontalenUeberlauf(
            String pfad, int breite, ColorScheme farbschema) {
        try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                     .setViewportSize(breite, 800)
                     .setColorScheme(farbschema));
             Page page = kontext.newPage()) {
            var antwort = page.navigate("http://localhost:" + port + pfad);
            assertThat(antwort).as("Die Seite %s wird geladen", pfad).isNotNull();
            assertThat(antwort.status()).as("HTTP-Status auf %s", pfad).isEqualTo(200);
            String dimensionen = (String) page.evaluate(
                    "() => JSON.stringify({"
                            + "viewport: document.documentElement.clientWidth,"
                            + "document: document.documentElement.scrollWidth"
                            + "})");
            assertThat((Boolean) page.evaluate(
                    "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
                    .as("Die Seite %s darf bei %d px und %s nicht horizontal überlaufen (%s)",
                            pfad, breite, farbschema, dimensionen)
                    .isTrue();
            pruefeAxe(page, pfad + "-" + breite + "-" + farbschema.name());
            if (breite == 360 && List.of("/impressum", "/datenschutz", "/agb").contains(pfad)) {
                String farbname = farbschema == ColorScheme.LIGHT ? "hell" : "dunkel";
                page.screenshot(new Page.ScreenshotOptions().setPath(
                        Path.of("target/auftrag-2.10-nachher-" + pfad.substring(1)
                                + "-360-" + farbname + ".png")));
            }
        }
    }

    private String bodyHintergrundfarbe(String pfad, ColorScheme farbschema) {
        try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                     .setColorScheme(farbschema));
             Page page = kontext.newPage()) {
            page.navigate("http://localhost:" + port + pfad);
            return (String) page.evaluate("() => getComputedStyle(document.body).backgroundColor");
        }
    }

    private void pruefeSystemUndKnopfWirken(Page page, String pfad) {
        assertThat((String) page.evaluate("() => getComputedStyle(document.body).backgroundColor"))
                .as("Dunkle Systemeinstellung auf %s", pfad)
                .isEqualTo("rgb(29, 43, 37)");

        page.locator("#theme-toggle").click();
        assertThat((String) page.evaluate("() => getComputedStyle(document.body).backgroundColor"))
                .as("Der Knopf schaltet %s auf hell", pfad)
                .isEqualTo("rgb(243, 245, 242)");

        page.locator("#theme-toggle").click();
        assertThat((String) page.evaluate("() => getComputedStyle(document.body).backgroundColor"))
                .as("Der Knopf schaltet %s auf dunkel", pfad)
                .isEqualTo("rgb(29, 43, 37)");
    }

    private void pruefeDrosselungsseiteMitFarbschemaKnopf() {
        Set<UUID> bestehendeEintraege = new java.util.HashSet<>(
                jdbc.queryForList("select id from formular_drosselung", UUID.class));
        try {
            boolean gedrosselt = false;
            for (int versuch = 0; versuch < 11; versuch++) {
                if (!formularDrosselung.erfasseEingabe(Formular.PILOT, "127.0.0.1")) {
                    gedrosselt = true;
                    break;
                }
            }
            assertThat(gedrosselt).isTrue();

            try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                         .setColorScheme(ColorScheme.DARK));
                 Page page = kontext.newPage()) {
                page.navigate("http://127.0.0.1:" + port + "/pilot");
                page.locator("#organisationsName").fill("Beispielverein");
                page.locator("#bereich").selectOption("BALLSPORT");
                page.locator("#plz").fill("8000");
                page.locator("#ort").fill("Beispielort");
                page.locator("#vorname").fill("Beispiel");
                page.locator("#nachname").fill("Kontakt");
                page.locator("#email").fill("pilot-drosselung@example.test");
                page.locator("#einwilligung").check();
                page.locator("#homepage").evaluate("element => element.value = 'Beispiel'");
                page.locator("form button[type=submit]").last().click();
                page.locator("#drosselung-titel").waitFor();

                pruefeSystemUndKnopfWirken(page, "/pilot/drosselung");
            }
        } finally {
            jdbc.queryForList("select id from formular_drosselung", UUID.class).stream()
                    .filter(id -> !bestehendeEintraege.contains(id))
                    .forEach(id -> jdbc.update("delete from formular_drosselung where id = ?", id));
        }
    }

    private void pruefeHomeFarben(ColorScheme farbschema) {
        pruefeFarbigeKarten("/", farbschema, ".builder-preview", ".signup-form");
        String rubrikfarbe;
        try (BrowserContext farbContext = browser.newContext(new Browser.NewContextOptions()
                .setColorScheme(farbschema));
             Page page = farbContext.newPage()) {
            page.navigate("http://localhost:" + port + "/");
            rubrikfarbe = (String) page.evaluate(
                    "() => getComputedStyle(document.querySelector('.hero .kicker')).color");
        }
        assertThat(rubrikfarbe)
                .as("Die Hero-Rubrik soll im Farbschema %s neutral bleiben", farbschema)
                .isNotEqualTo("rgb(139, 58, 31)");
    }

    private void pruefeSponsorFarben(ColorScheme farbschema) {
        pruefeFarbigeKarten("/sponsoren", farbschema, ".search-demo", ".cockpit-preview");
    }

    @SuppressWarnings("unchecked")
    private void pruefeFarbigeKarten(String pfad, ColorScheme farbschema, String... selectors) {
        try (BrowserContext farbContext = browser.newContext(new Browser.NewContextOptions()
                .setColorScheme(farbschema));
             Page page = farbContext.newPage()) {
            page.navigate("http://localhost:" + port + pfad);
            List<Map<String, String>> kartenStyles = (List<Map<String, String>>) page.evaluate(
                    "selectors => selectors.map(selector => {"
                            + "const stil = getComputedStyle(document.querySelector(selector));"
                            + "return {hintergrund: stil.backgroundColor};"
                            + "})", (Object) selectors);

            assertThat(kartenStyles).hasSize(2).allSatisfy(stil -> {
                assertThat(stil.get("hintergrund"))
                        .as("Hintergrundfarbe auf %s im Farbschema %s", pfad, farbschema)
                        .isNotEqualTo("rgba(0, 0, 0, 0)");
            });
        }
    }

    @SuppressWarnings("unchecked")
    private void pruefeMitContext(String pfad, BrowserContext ctx) {
        try (Page page = ctx.newPage()) {
            page.navigate("http://localhost:" + port + pfad);
            pruefeAxe(page, pfad);
        }
    }

    private void pruefeBeratungsfehler(int breite, ColorScheme farbschema) {
        leereBeratungsdrosselung();
        try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                .setViewportSize(breite, 800)
                .setColorScheme(farbschema));
             Page page = kontext.newPage()) {
            page.navigate("http://localhost:" + port + dynamischeVorteilsseitePfad);
            page.locator("#beratung-vorname").fill("Beispiel");
            page.locator("#beratung-nachname").fill("Mitglied");
            page.locator("#beratung-telefon").fill("000 000 00 00");
            page.locator("#beratung-einwilligung").check();
            page.locator("input[name='einwilligungsKennung']")
                    .evaluate("element => element.value = 'veraltete-kennung'");
            page.locator("#beratungsformular button[type=submit]").click();
            page.locator(".vorteilsseite-beratung-fehler").waitFor();
            page.waitForLoadState(LoadState.LOAD);
            page.waitForFunction("() => document.activeElement.id === 'beratung-einwilligung'");
            assertThat((Boolean) page.locator("#beratung-einwilligung")
                    .evaluate("element => element === document.activeElement"))
                    .as("Die Einwilligung erhält bei geändertem Wortlaut den Fokus")
                    .isTrue();
            assertThat(page.locator("#beratung-einwilligung").getAttribute("aria-describedby"))
                    .contains("beratung-einwilligung-kennung-fehler");
            assertThat(page.locator(".vorteilsseite-beratung-fehler").innerText())
                    .contains("Der Empfänger oder Wortlaut hat sich geändert.");
            assertThat(page.locator("#beratung-einwilligung").isChecked()).isFalse();
            assertThat(page.locator("#beratung-vorname").inputValue()).isEqualTo("Beispiel");
            assertThat(page.locator("#beratung-nachname").inputValue()).isEqualTo("Mitglied");
            assertThat(page.locator("#beratung-telefon").inputValue()).isEqualTo("000 000 00 00");
            assertThat(page.locator("input[name='einwilligungsKennung']").inputValue())
                    .isNotEqualTo("veraltete-kennung");
            assertThat((Boolean) page.evaluate(
                    "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
                    .as("Die Fehlerseite darf bei %d px im Farbschema %s nicht horizontal scrollen",
                            breite, farbschema)
                    .isTrue();
            pruefeAxe(page, dynamischeVorteilsseitePfad + "-beratung-fehler");
        }
    }

    private void pruefeAnlassEinwilligungsfehler(int breite, ColorScheme farbschema, boolean geaenderteEinwilligung) {
        leereBeratungsdrosselung();
        try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                .setViewportSize(breite, 800)
                .setColorScheme(farbschema));
             Page page = kontext.newPage()) {
            page.navigate("http://localhost:" + port + anlassKontaktPfad);
            page.locator("#anlass-vorname").fill("Beispiel");
            page.locator("#anlass-nachname").fill("Kontakt");
            page.locator("#anlass-email").fill("kontakt@example.test");
            if (geaenderteEinwilligung) {
                page.locator("#anlass-einwilligung").check();
                page.locator("input[name='einwilligungsKennung']")
                        .evaluate("element => element.value = 'veraltete-kennung'");
            }
            page.locator(".anlass-kontakt form button[type=submit]").click();

            String fehlerId = geaenderteEinwilligung
                    ? "anlass-einwilligung-kennung-fehler"
                    : "anlass-einwilligung-fehler";
            page.locator("#" + fehlerId).waitFor();
            assertThat(page.locator("#anlass-einwilligung").getAttribute("aria-invalid")).isEqualTo("true");
            assertThat(page.locator("#anlass-einwilligung").getAttribute("aria-describedby")).contains(fehlerId);
            pruefeAxe(page, anlassKontaktPfad + "-einwilligung-" + breite + "-" + farbschema.name());
            assertThat((Boolean) page.evaluate(
                    "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
                    .as("Die Anlass-Einwilligung darf bei %d px und %s nicht horizontal scrollen",
                            breite, farbschema)
                    .isTrue();
        }
    }

    private void pruefeKontaktwegFehlt(int breite, ColorScheme farbschema) {
        leereBeratungsdrosselung();
        try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                .setViewportSize(breite, 800)
                .setColorScheme(farbschema));
             Page page = kontext.newPage()) {
            page.navigate("http://localhost:" + port + dynamischeVorteilsseitePfad);
            page.locator("#beratung-vorname").fill("Beispiel");
            page.locator("#beratung-nachname").fill("Kontakt");
            page.locator("#beratung-einwilligung").check();
            page.locator("#beratungsformular button[type=submit]").click();
            page.locator("#beratung-kontaktweg-fehler").waitFor();
            page.waitForFunction("() => document.activeElement.id === 'beratung-telefon'");
            assertThat(page.locator("#beratung-telefon").getAttribute("aria-describedby"))
                    .contains("beratung-kontaktweg-fehler");
            pruefeAxe(page, dynamischeVorteilsseitePfad + "-kontaktweg-fehlt-" + breite + "-" + farbschema.name());
        }
    }

    private void leereBeratungsdrosselung() {
        jdbc.update("delete from formular_drosselung where formular = ?", Formular.BERATUNG.name());
    }

    private void fokussiereMitTab(Page page, String selector) {
        boolean gefunden = false;
        for (int i = 0; i < 80; i++) {
            page.keyboard().press("Tab");
            if (Boolean.TRUE.equals(page.locator(selector)
                    .evaluate("element => element === document.activeElement"))) {
                gefunden = true;
                break;
            }
        }
        assertThat(gefunden).as("Tastaturfokus erreicht %s", selector).isTrue();
    }

    private void pruefeFokusSichtbar(Page page, String selector) {
        assertThat(page.locator(selector).evaluate("element => getComputedStyle(element).outlineStyle"))
                .as("Der Fokus auf %s ist sichtbar", selector)
                .isNotEqualTo("none");
    }

    private void pruefeAngemeldeteSeite(String pfad, int breite, ColorScheme farbschema) {
        try (BrowserContext kontext = browser.newContext(new Browser.NewContextOptions()
                .setViewportSize(breite, 800)
                .setColorScheme(farbschema))) {
            kontext.addCookies(authContext.cookies());
            try (Page page = kontext.newPage()) {
                page.navigate("http://localhost:" + port + pfad);
                assertThat((Boolean) page.evaluate(
                        "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
                        .as("%s darf bei %d px und %s nicht seitlich scrollen",
                                pfad, breite, farbschema)
                        .isTrue();
                if (pfad.equals("/admin/benutzer") && breite == 360) {
                    assertThat(page.locator(".admin-table-wrapper").evaluate(
                            "element => getComputedStyle(element).overflowX"))
                            .as("Die Benutzertabelle scrollt in ihrem eigenen Rahmen")
                            .isEqualTo("auto");
                    assertThat((Boolean) page.locator(".admin-table").evaluate(
                            "element => element.scrollWidth > element.parentElement.clientWidth"))
                            .as("Die breite Benutzertabelle bleibt innerhalb ihres Scrollrahmens")
                            .isTrue();
                }
                if (pfad.equals("/admin") && breite == 1280 && farbschema == ColorScheme.LIGHT) {
                    boolean sidebarFokus = false;
                    for (int versuch = 0; versuch < 20 && !sidebarFokus; versuch++) {
                        page.keyboard().press("Tab");
                        sidebarFokus = (Boolean) page.evaluate(
                                "() => document.activeElement.matches('.dash-nav-item')");
                    }
                    assertThat(sidebarFokus)
                            .as("Ein Seitenleisten-Eintrag ist per Tastatur erreichbar")
                            .isTrue();
                    pruefeFokusSichtbar(page, ".dash-nav-item:focus-visible");
                }
                pruefeAxe(page, pfad + "-" + breite + "-" + farbschema.name());
            }
        }
    }

    private void pruefePilotOeffentlichenZustand(Page page, String pfad, ColorScheme farbschema) {
        for (int breite : List.of(360, 1280)) {
            page.setViewportSize(breite, 800);
            assertThat((Boolean) page.evaluate(
                    "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
                    .as("%s darf bei %d px und %s nicht horizontal scrollen",
                            pfad, breite, farbschema)
                    .isTrue();
            pruefeAxe(page, pfad + "-" + breite + "-" + farbschema.name());
            if (farbschema == ColorScheme.LIGHT) {
                page.screenshot(new Page.ScreenshotOptions()
                        .setPath(Path.of("target/pilot-demo-" + breite + ".png"))
                        .setType(ScreenshotType.PNG)
                        .setFullPage(true));
            }
        }
    }

    private void pruefeOeffentlichenZustand(Page page, String pfad) {
        for (int breite : List.of(360, 1280)) {
            for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
                page.setViewportSize(breite, 800);
                page.emulateMedia(new Page.EmulateMediaOptions().setColorScheme(farbschema));
                assertThat((Boolean) page.evaluate(
                        "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
                        .as("%s darf bei %d px und %s nicht horizontal scrollen",
                                pfad, breite, farbschema)
                        .isTrue();
                pruefeAxe(page, pfad + "-" + breite + "-" + farbschema.name());
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void pruefeAxe(Page page, String pfad) {
        page.addScriptTag(new Page.AddScriptTagOptions().setContent(axeSource));
        Object raw = page.evaluate(
                "async () => { const r = await axe.run({"
                        + " runOnly: { type: 'tag', values: "
                        + "['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa'] }"
                        + " }); return r.violations; }");
        List<Map<String, Object>> violations = (List<Map<String, Object>>) raw;
        List<Map<String, Object>> kritisch = violations.stream()
                .filter(v -> BLOCKING_IMPACTS.contains((String) v.get("impact")))
                .filter(v -> !ZUGELASSENE_IDS.contains((String) v.get("id")))
                .toList();

        if (!kritisch.isEmpty()) {
            Path screenshot = Path.of("target/a11y-" + pfad.replace("/", "_") + ".png");
            page.screenshot(new Page.ScreenshotOptions()
                    .setPath(screenshot)
                    .setType(ScreenshotType.PNG)
                    .setFullPage(true));
        }

        assertThat(kritisch)
                .as("Seite %s hat WCAG-2.1-AA-Verstösse (serious/critical) — "
                        + "Screenshot in target/a11y-%s.png", pfad, pfad.replace("/", "_"))
                .extracting(v -> {
                    Object nodes = v.get("nodes");
                    String target = "?";
                    String details = "";
                    if (nodes instanceof List<?> ns && !ns.isEmpty()
                            && ns.get(0) instanceof Map<?, ?> firstNode) {
                        Object tg = firstNode.get("target");
                        if (tg != null) target = tg.toString();
                        Object failureSummary = firstNode.get("failureSummary");
                        if (failureSummary != null) details = " — " + failureSummary;
                    }
                    return v.get("id") + " @ " + target + ": " + v.get("description") + details;
                })
                .isEmpty();
    }
}
