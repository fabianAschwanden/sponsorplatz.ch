package ch.sponsorplatz.e2e;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT,
        properties = "server.port=18087")
@ActiveProfiles({"dev", "funktionen-an"})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class StartseiteAbnahmeIT {

    private static final String BASIS = "http://localhost:18087";
    // Baseline measured before this change on the rendered main area, without legal text or engagement cards.
    private static final int WORTZAHL_VORHER = 2_438;
    private static final int WORTZAHL_MAX = (int) Math.floor(WORTZAHL_VORHER * 0.55);
    private static final Map<String, Integer> ABSCHNITTE_VORHER = Map.of(
            "vereine", 168,
            "baukasten", 174,
            "ablauf", 125,
            "sponsoren", 367,
            "anmelden", 133);

    private Playwright playwright;
    private Browser browser;

    @BeforeAll
    void browserStarten() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch();
    }

    @AfterAll
    void browserSchliessen() {
        if (browser != null) browser.close();
        if (playwright != null) playwright.close();
    }

    @Test
    @DisplayName("Die Startseite bleibt unter 55 Prozent der bisherigen Wortzahl")
    void wortzahlBleibtUnterDerObergrenze() {
        try (BrowserContext context = browser.newContext();
             Page page = context.newPage()) {
            page.navigate(BASIS + "/");
            page.locator("main.landing").evaluate(
                    "element => {"
                            + "element.querySelector('#datenschutzerklaerung')?.remove();"
                            + "element.querySelectorAll('.engagement-card').forEach(card => card.remove());"
                            + "}");
            int wortzahl = wortzahlOhneGeschlosseneErklaerungen(page, "main.landing");

            assertThat(wortzahl)
                    .as("Wortzahl (vorher %s, höchstens 55 Prozent)", WORTZAHL_VORHER)
                    .isLessThanOrEqualTo(WORTZAHL_MAX);
            System.out.printf("Wörter Hauptinhalt ohne Rechtstext/Engagementkarten: %s → %s (max. %s)%n",
                    WORTZAHL_VORHER, wortzahl, WORTZAHL_MAX);

            ABSCHNITTE_VORHER.forEach((id, vorher) -> {
                String route = id.equals("sponsoren") ? "/sponsoren" : "/";
                page.navigate(BASIS + route);
                int aktuell = wortzahlOhneGeschlosseneErklaerungen(page, "#" + id);
                int maximal = (int) Math.floor(vorher * 0.55);
                assertThat(aktuell)
                        .as("Wortzahl in #%s (vorher %s, höchstens 55 Prozent)", id, vorher)
                        .isLessThanOrEqualTo(maximal);
                System.out.printf("Wortzahl #%s: %s → %s%n", id, vorher, aktuell);
            });
        }
    }

    private int wortzahlOhneGeschlosseneErklaerungen(Page page, String selector) {
        return ((Number) page.locator(selector).evaluate(
                "element => {"
                        + "const inhalte = [...element.querySelectorAll("
                        + "'details:not([open]) > :not(summary)')];"
                        + "const vorher = inhalte.map(inhalt => inhalt.hidden);"
                        + "try {"
                        + "inhalte.forEach(inhalt => inhalt.hidden = true);"
                        + "return element.innerText.trim().split(/\\s+/).filter(Boolean).length;"
                        + "} finally {"
                        + "inhalte.forEach((inhalt, index) => inhalt.hidden = vorher[index]);"
                        + "}"
                        + "}"))
                .intValue();
    }

    @Test
    @DisplayName("Vereinsstartseite, Sponsorenseite und Rollenwahl sind getrennt")
    void seitenUndRollenFunktionieren() {
        try (BrowserContext context = browser.newContext();
             Page page = context.newPage()) {
            page.navigate(BASIS + "/");
            assertThat(page.locator("form").count()).isEqualTo(1);
            assertThat(page.locator("a[href='#anmelden']").count()).isEqualTo(1);
            assertThat(page.locator("#sponsoren").count()).isZero();
            assertThat(page.locator("#demo-search").count()).isZero();

            page.navigate(BASIS + "/?rolle=sponsor#anmelden");
            assertThat(page.locator("input[name='rolle']").inputValue()).isEqualTo("SPONSOR");
            assertThat(page.locator("[data-role-choice='sponsor']").isChecked()).isTrue();
            assertThat(page.locator("#sponsor-art").isVisible()).isTrue();

            page.navigate(BASIS + "/sponsoren");
            assertThat(page.locator("form").count()).isZero();
            assertThat(page.locator("a[href='/?rolle=sponsor#anmelden']").count()).isEqualTo(1);
            assertThat(page.locator(".search-demo .sample-label").innerText()).isEqualToIgnoringCase("Beispielsuche");
            page.locator("#demo-search").fill("turnen");
            assertThat(page.locator(".search-result").nth(0).isVisible()).isFalse();
            assertThat(page.locator(".search-result").nth(1).isVisible()).isTrue();
            page.locator("#demo-reset").click();
            assertThat(page.locator(".search-result").nth(0).isVisible()).isTrue();
        }
    }

    @Test
    @DisplayName("Baukasten und datensparsamer Entwurf funktionieren")
    void baukastenUndEntwurfFunktionieren() {
        try (BrowserContext context = browser.newContext();
             Page page = context.newPage()) {
            page.navigate(BASIS + "/?rolle=verein#anmelden");

            page.locator("#builder-package-name").fill("Beispielpaket");
            page.locator(".builder-option[data-offer='schnuppern']").click();
            assertThat(page.locator("#builder-preview-title").innerText()).isEqualTo("Beispielpaket");
            assertThat(page.locator("#builder-preview-list").innerText()).contains("Schnuppertraining");

            page.locator("#organisation").fill("Beispielverein");
            page.locator("#bereich").selectOption("BALLSPORT");
            page.locator("#plz").fill("5400");
            page.locator("#ort").fill("Baden");
            page.locator("[data-next='1']").click();
            page.locator(".optional-fields summary").click();
            page.locator("#paketname").fill("Beispielpaket");
            page.locator("#mitgliederzahl").fill("2400");
            page.locator("[name='gegenleistungen'][value='schnuppertraining']").check();
            page.locator("[data-next='2']").click();
            page.locator("#vorname").fill("Beispiel");
            page.locator("#nachname").fill("Kontakt");
            page.locator("#email").fill("kontakt@example.test");
            page.locator("#save-draft").click();

            @SuppressWarnings("unchecked")
            Map<String, Object> entwurf = (Map<String, Object>) page.evaluate(
                    "() => JSON.parse(localStorage.getItem('sponsorplatz-startseite-entwurf-v1'))");
            assertThat(entwurf).containsEntry("organisationsName", "Beispielverein")
                    .containsEntry("paketname", "Beispielpaket")
                    .containsEntry("mitgliederzahl", "2400")
                    .containsEntry("gegenleistungen:schnuppertraining", true)
                    .doesNotContainKeys("vorname", "nachname", "email", "telefon", "funktion", "einwilligung", "_csrf");

            page.reload();
            assertThat(page.locator("#organisation").inputValue()).isEqualTo("Beispielverein");
            assertThat(page.locator("#paketname").inputValue()).isEqualTo("Beispielpaket");
            assertThat(page.locator("#vorname").inputValue()).isEmpty();
        }
    }

    @Test
    @DisplayName("Beide öffentlichen Seiten passen auf 360 Pixel in hellem und dunklem Modus")
    void oeffentlicheSeitenBleibenAufMobilenBildschirmenOhneHorizontalScrollen() {
        try (BrowserContext context = browser.newContext(new Browser.NewContextOptions()
                     .setViewportSize(360, 800));
             Page page = context.newPage()) {
            for (String pfad : new String[]{"/", "/sponsoren"}) {
                page.navigate(BASIS + pfad);
                for (String farbschema : new String[]{"light", "dark"}) {
                    page.evaluate("theme => document.documentElement.dataset.theme = theme", farbschema);
                    boolean horizontalScroll = (Boolean) page.evaluate(
                            "() => document.documentElement.scrollWidth > document.documentElement.clientWidth");
                    assertThat(horizontalScroll)
                            .as("Kein horizontales Scrollen für %s im %s-Modus", pfad, farbschema)
                            .isFalse();
                }
            }
        }
    }

    @Test
    @DisplayName("Alte Rechtsseiten-Anker führen zu den Rechtsseiten; andere Anker bleiben auf der Startseite")
    void alteRechtsseitenAnkerWerdenWeitergeleitet() {
        try (BrowserContext context = browser.newContext();
             Page page = context.newPage()) {
            page.navigate(BASIS + "/#impressum");
            page.waitForURL("**/impressum");
            assertThat(page.url()).endsWith("/impressum");

            page.navigate(BASIS + "/#datenschutzerklaerung");
            page.waitForURL("**/datenschutz");
            assertThat(page.url()).endsWith("/datenschutz");

            page.navigate(BASIS + "/#ablauf");
            assertThat(page.url()).endsWith("/#ablauf");
            assertThat(page.locator("#ablauf").isVisible()).isTrue();
        }

        try (BrowserContext ohneJavaScript = browser.newContext(
                     new Browser.NewContextOptions().setJavaScriptEnabled(false));
             Page page = ohneJavaScript.newPage()) {
            page.navigate(BASIS + "/#impressum");
            assertThat(page.url()).endsWith("/#impressum");
            assertThat(page.locator("#impressum").isVisible()).isTrue();
        }
    }
}
