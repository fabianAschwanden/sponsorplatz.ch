package ch.sponsorplatz.e2e;

import ch.sponsorplatz.anfrage.SponsoringAnfrageService;
import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.engagement.application.EngagementAbfragen;
import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.lead.application.LeadEingangPort;
import ch.sponsorplatz.lead.application.LeadEingabe;
import ch.sponsorplatz.lead.application.LeadService;
import ch.sponsorplatz.lead.domain.LeadQuelle;
import ch.sponsorplatz.lead.domain.LeadStatus;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.organisation.SponsorBranche;
import ch.sponsorplatz.projekt.Projekt;
import ch.sponsorplatz.projekt.ProjektRepository;
import ch.sponsorplatz.projekt.Sichtbarkeit;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.projekt.SponsoringPaketRepository;
import ch.sponsorplatz.sponsorart.application.SponsorArtSpeicherPort;
import ch.sponsorplatz.sponsorart.domain.SponsorArt;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.ColorScheme;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

public class AgenturMarkeSteps {

    private static final String AXE_RESOURCE = "/a11y/axe.min.js";
    private static final List<String> BLOCKING_IMPACTS = List.of("serious", "critical");
    private static final UUID PILOT_REGION_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final String MARKEN_EMAIL = "marke@example.test";
    private static final String MARKEN_PASSWORT = "Marke1234!";

    @Autowired private E2EContext ctx;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private AppUserRepository benutzer;
    @Autowired private MitgliedschaftService mitgliedschaften;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ProjektRepository projekte;
    @Autowired private SponsoringPaketRepository pakete;
    @Autowired private SponsoringAnfrageService anfragen;
    @Autowired private GegenleistungPaketAnwendung gegenleistungen;
    @Autowired private EngagementAbfragen engagements;
    @Autowired private LeadEingangPort leadEingang;
    @Autowired private LeadService leads;
    @Autowired private SponsorArtSpeicherPort sponsorArten;
    @Autowired private JdbcTemplate jdbc;

    @Angenommen("eine Agentur hat eine Marke, ein Engagement und Kontakte")
    @Transactional
    public void agenturHatMarkeEngagementUndKontakte() {
        Organisation agentur = organisationen.findBySlug("muster-versicherung").orElseThrow();
        Organisation marke = neueOrganisation("Beispielmarke E2E", "beispielmarke-e2e");
        Organisation fremdeMarke = neueOrganisation("Beispielmarke fremd E2E", "beispielmarke-fremd-e2e");
        legeMitgliedAn(marke, MARKEN_EMAIL, MARKEN_PASSWORT, Rolle.ORG_VIEWER);
        sponsorArten.setzeArtAusPilot(marke.getId(), SponsorArt.MARKE);
        sponsorArten.setzeArtAusPilot(fremdeMarke.getId(), SponsorArt.MARKE);
        sponsorArten.speichereProfil(
                agentur.getId(), SponsorArt.AGENTUR, marke.getId(), Set.of(PILOT_REGION_ID));

        Organisation verein = neuerVerein();
        UUID engagementId = erstelleEngagement(agentur, verein);
        UUID vorteilsseiteId = erstelleVorteilsseite(agentur, verein);
        erstelleKontakt(agentur, vorteilsseiteId, LeadStatus.NEU);
        erstelleKontakt(agentur, vorteilsseiteId, LeadStatus.BERATUNG);
        erstelleKontakt(agentur, vorteilsseiteId, LeadStatus.KUNDE);

        ctx.getDaten().put("agenturMarkeMarkeSlug", marke.getSlug());
        ctx.getDaten().put("agenturMarkeAgenturSlug", agentur.getSlug());
        ctx.getDaten().put("agenturMarkeFremdeMarkeSlug", fremdeMarke.getSlug());
        ctx.getDaten().put("agenturMarkeEngagementId", engagementId);
    }

    @Wenn("die Agentur ihre Übersicht öffnet")
    public void agenturOeffnetUebersicht() {
        Page page = ctx.getPage();
        anmelden(E2EFixtures.SPONSOR_EMAIL, E2EFixtures.SPONSOR_PASSWORT);
        page.navigate(ctx.getBaseUrl() + "/organisationen/" + slug("agenturMarkeAgenturSlug") + "/agentur");
    }

    @Dann("sieht die Agentur Anfragen, Engagements und Kontakte an einem Ort")
    public void agenturSiehtAktivitaeten() {
        Page page = ctx.getPage();
        assertThat(page.locator("main").innerText()).contains("Agenturübersicht");
        assertThat(page.locator(".agentur-karten a[href='/anfragen']").count()).isPositive();
        assertThat(page.locator(".agentur-karten a[href*='/engagements']").count()).isPositive();
        assertThat(page.locator(".agentur-karten a[href*='/kontakte']").count()).isPositive();
        pruefeAnsichtAufHandyUndDesktop(page, "Agenturübersicht");
    }

    @Wenn("die Marke das Agentur-Cockpit öffnet")
    public void markeOeffnetAgenturCockpit() {
        anmelden(MARKEN_EMAIL, MARKEN_PASSWORT);
        ctx.getPage().navigate(
                ctx.getBaseUrl() + "/organisationen/" + slug("agenturMarkeMarkeSlug") + "/cockpit");
    }

    @Dann("sieht die Marke Kennzahlen je Marktgebiet ohne Personendaten")
    public void markeSiehtKennzahlenOhnePersonendaten() {
        String inhalt = ctx.getPage().locator("main").innerText();
        assertThat(inhalt)
                .contains("Pilot", "CHF 100.00", "3", "1")
                .doesNotContain("Beispielvorname", "Beispielnachname", "kontakt@example.test");
        pruefeAnsichtAufHandyUndDesktop(ctx.getPage(), "Marken-Cockpit");
    }

    @Dann("der Zugriff auf Kontakte und eine fremde Marke bleibt verborgen")
    public void kontaktUndFremdeMarkeBleibenVerborgen() {
        Page page = ctx.getPage();
        Response kontaktAntwort = page.navigate(ctx.getBaseUrl()
                + "/organisationen/" + slug("agenturMarkeAgenturSlug") + "/kontakte");
        assertThat(kontaktAntwort.status()).isEqualTo(404);

        Response markenAntwort = page.navigate(ctx.getBaseUrl()
                + "/organisationen/" + slug("agenturMarkeFremdeMarkeSlug") + "/cockpit");
        assertThat(markenAntwort.status()).isEqualTo(404);
    }

    private void anmelden(String email, String passwort) {
        Page page = ctx.getPage();
        ctx.getBrowserContext().clearCookies();
        page.navigate(ctx.getBaseUrl() + "/login");
        page.locator("#username").fill(email);
        page.locator("#password").fill(passwort);
        page.locator("button[type=submit]").first().click();
        page.waitForFunction("() => !location.pathname.endsWith('/login')");
    }

    private UUID erstelleEngagement(Organisation sponsor, Organisation verein) {
        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName("Beispielprojekt Agentur und Marke");
        projekt.setSlug("agentur-marke-" + UUID.randomUUID());
        projekt.setOrt("Beispielort");
        projekt.setSichtbarkeit(Sichtbarkeit.OEFFENTLICH);
        projekt.setStartDatum(LocalDate.now().minusDays(30));
        projekt.setEndDatum(LocalDate.now().plusDays(30));
        projekt = projekte.saveAndFlush(projekt);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName("Beispielpaket Agentur und Marke");
        paket.setPreisChf(new BigDecimal("100.00"));
        paket = pakete.saveAndFlush(paket);
        gegenleistungen.speichere(paket.getId(), List.of(
                new GegenleistungEingabe("stand", 50, "Beispielgäste", "Ein Anlass")));

        var anfrage = anfragen.erstelle(
                paket, sponsor, verein, "Beispielanfrage", "Beispielkontakt", "kontakt@example.test", null);
        anfragen.annehme(anfrage.getId(), "Beispielzusage");
        return engagements.findeIdsNachAnfragen(List.of(anfrage.getId())).get(anfrage.getId());
    }

    private UUID erstelleVorteilsseite(Organisation sponsor, Organisation verein) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into vorteilsseite (
                    id, verein_id, partner_id, kurzlink, partnerin_mit_namen, status,
                    freigabe_verein_am, freigabe_partner_am)
                values (?, ?, ?, ?, false, 'FREIGEGEBEN', current_timestamp, current_timestamp)
                """, id, verein.getId(), sponsor.getId(), id.toString().substring(0, 8));
        return id;
    }

    private void erstelleKontakt(Organisation sponsor, UUID seiteId, LeadStatus status) {
        var kontakt = leadEingang.legeKontaktAn(new LeadEingabe(
                sponsor.getId(), LeadQuelle.VORTEILSSEITE, "VORTEILSSEITE", seiteId,
                "Beispielvorname", "Beispielnachname", null, "kontakt@example.test"), true, "Testwortlaut");
        if (status != LeadStatus.NEU) {
            leads.aktualisiereStatus(sponsor.getSlug(), E2EFixtures.SPONSOR_EMAIL, kontakt.leadId(), status);
        }
    }

    private void legeMitgliedAn(Organisation organisation, String email, String passwort, Rolle rolle) {
        AppUser user = new AppUser();
        user.setEmail(email);
        // Lang, damit die Breitenprüfung unabhängig von der Schrift des Rechners greift
        user.setAnzeigename("Beispielmitglied Marke mit langem Namen");
        user.setPasswortHash(passwordEncoder.encode(passwort));
        user.setEmailVerifiziert(true);
        user.setAktiv(true);
        user.setOnboardingGesehen(true);
        AppUser gespeichert = benutzer.saveAndFlush(user);
        mitgliedschaften.fuegeHinzu(organisation.getId(), gespeichert.getId(), rolle, null);
    }

    private Organisation neueOrganisation(String name, String slug) {
        Organisation organisation = new Organisation();
        organisation.setName(name);
        organisation.setSlug(slug);
        organisation.setTyp(OrgTyp.UNTERNEHMEN);
        organisation.setSponsorBranche(SponsorBranche.VERSICHERUNG);
        organisation.setStatus(OrgStatus.ACTIVE);
        organisation.setBeispiel(true);
        return organisationen.saveAndFlush(organisation);
    }

    private Organisation neuerVerein() {
        Organisation verein = new Organisation();
        verein.setName("Beispielverein Agentur und Marke");
        verein.setSlug("agentur-marke-verein-" + UUID.randomUUID());
        verein.setTyp(OrgTyp.VEREIN);
        verein.setBranche(Branche.SPORT);
        verein.setStatus(OrgStatus.ACTIVE);
        verein.setBeispiel(true);
        return organisationen.saveAndFlush(verein);
    }

    private String slug(String key) {
        return ctx.daten(key);
    }

    private void pruefeAnsichtAufHandyUndDesktop(Page page, String titel) {
        for (int breite : List.of(320, 360, 1280)) {
            page.setViewportSize(breite, 800);
            for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
                page.emulateMedia(new Page.EmulateMediaOptions().setColorScheme(farbschema));
                page.reload();
                assertThat((Boolean) page.evaluate(
                        "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
                        .as("%s darf bei %d px und %s nicht horizontal scrollen", titel, breite, farbschema)
                        .isTrue();
                pruefeAxe(page, titel + "-" + breite + "-" + farbschema.name());
            }
        }
        page.setViewportSize(1280, 800);
        page.emulateMedia(new Page.EmulateMediaOptions().setColorScheme(ColorScheme.LIGHT));
        page.reload();
    }

    @SuppressWarnings("unchecked")
    private void pruefeAxe(Page page, String ansicht) {
        page.addScriptTag(new Page.AddScriptTagOptions().setContent(ladeAxe()));
        List<Map<String, Object>> verstosse = (List<Map<String, Object>>) page.evaluate(
                "async () => { const r = await axe.run({"
                        + " runOnly: { type: 'tag', values: "
                        + "['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa']"
                        + " } }); return r.violations; }");
        List<Map<String, Object>> blockierendeVerstoesse = verstosse.stream()
                .filter(verstoss -> BLOCKING_IMPACTS.contains((String) verstoss.get("impact")))
                .toList();
        assertThat(blockierendeVerstoesse)
                .as("%s hat WCAG-2.1-AA-Verstösse", ansicht)
                .isEmpty();
    }

    private String ladeAxe() {
        try (var in = getClass().getResourceAsStream(AXE_RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("axe.min.js fehlt im Classpath unter " + AXE_RESOURCE);
            }
            return new String(in.readAllBytes());
        } catch (IOException ex) {
            throw new IllegalStateException("axe.min.js konnte nicht geladen werden.", ex);
        }
    }
}
