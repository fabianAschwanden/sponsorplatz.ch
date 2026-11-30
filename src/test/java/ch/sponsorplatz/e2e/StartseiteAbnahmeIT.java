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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT,
        properties = "server.port=18087")
@ActiveProfiles({"dev", "funktionen-an"})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class StartseiteAbnahmeIT {

    private static final String BASIS = "http://localhost:18087";
    private static final double MINDESTANTEIL = 0.9;
    private static final int VORLAGENHOEHE = 12_093;
    private static final Map<String, Integer> WORTZAHLEN = Map.ofEntries(
            Map.entry("vereine", 168),
            Map.entry("baukasten", 174),
            Map.entry("ablauf", 125),
            Map.entry("sponsoren", 367),
            Map.entry("mitglieder", 230),
            Map.entry("pilot", 104),
            Map.entry("datenschutz", 140),
            Map.entry("anmelden", 133),
            Map.entry("fragen", 105),
            Map.entry("los", 35),
            Map.entry("datenschutzerklaerung", 301));
    private static final Map<String, Integer> BEDIENELEMENTE = Map.of(
            "baukasten", 13,
            "sponsoren", 4);
    private static final Map<String, Integer> SVG_GRAFIKEN = Map.of(
            "vereine", 1,
            "baukasten", 11,
            "mitglieder", 2,
            "datenschutz", 5,
            "anmelden", 19,
            "fragen", 14,
            "los", 1);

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
    @DisplayName("Die Startseite bleibt innerhalb von zehn Prozent der Vorlagenwerte")
    void vorlagenwerteWerdenEingehalten() {
        try (BrowserContext context = browser.newContext(new Browser.NewContextOptions()
                     .setViewportSize(1280, 900));
             Page page = context.newPage()) {
            page.navigate(BASIS + "/");
            page.evaluate("() => document.fonts.ready");

            WORTZAHLEN.forEach((id, basis) -> {
                int ist = ((Number) page.locator("#" + id).evaluate(
                        "element => element.innerText.trim().split(/\\s+/).filter(Boolean).length")).intValue();
                assertThat(ist)
                        .as("Wortzahl im Abschnitt #%s (Vorlage %s)", id, basis)
                        .isGreaterThanOrEqualTo(mindestwert(basis));
            });

            BEDIENELEMENTE.forEach((id, basis) -> {
                int ist = page.locator("#" + id)
                        .locator("button, input:not([type=hidden]), select, textarea").count();
                assertThat(ist)
                        .as("Bedienelemente im Abschnitt #%s (Vorlage %s)", id, basis)
                        .isGreaterThanOrEqualTo(mindestwert(basis));
            });

            SVG_GRAFIKEN.forEach((id, basis) -> {
                int ist = page.locator("#" + id).locator("svg").count();
                assertThat(ist)
                        .as("SVG-Grafiken im Abschnitt #%s (Vorlage %s)", id, basis)
                        .isGreaterThanOrEqualTo(mindestwert(basis));
            });

            int hoehe = ((Number) page.evaluate(
                    "() => { document.querySelector('#engagements')?.remove();"
                            + "return Math.max(document.body.scrollHeight, document.documentElement.scrollHeight); }"))
                    .intValue();
            assertThat(hoehe)
                    .as("Seitenhöhe bei 1280 px ohne Engagements (Vorlage %s px)", VORLAGENHOEHE)
                    .isGreaterThanOrEqualTo(mindestwert(VORLAGENHOEHE));
        }
    }

    @Test
    @DisplayName("Baukasten, Suche, Formularschritte und datensparsamer Entwurf funktionieren")
    void startseitenInteraktionenFunktionieren() {
        try (BrowserContext context = browser.newContext();
             Page page = context.newPage()) {
            page.navigate(BASIS + "/?rolle=verein#anmelden");

            page.locator("#builder-package-name").fill("Beispielpaket");
            page.locator("#builder-members").fill("2400");
            page.locator(".builder-option[data-offer='schnuppern']").click();
            page.locator("#builder-use").click();

            page.locator("#demo-search").fill("turnen");
            assertThat(page.locator(".search-result").nth(0).isVisible()).isFalse();
            assertThat(page.locator(".search-result").nth(1).isVisible()).isTrue();
            page.locator("#demo-reset").click();
            assertThat(page.locator(".search-result").nth(0).isVisible()).isTrue();

            page.locator("#organisation").fill("Beispielverein");
            page.locator("#bereich").selectOption("BALLSPORT");
            page.locator("#plz").fill("5400");
            page.locator("#ort").fill("Baden");
            page.locator("[data-next='1']").click();
            page.locator(".optional-fields summary").click();
            page.locator("#paketname").fill("Beispielpaket");
            page.locator("#mitgliederzahl").fill("2400");
            assertThat(page.locator("[name='gegenleistungen'][value='schnuppertraining']").isChecked()).isTrue();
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
    @DisplayName("Die Rollenwahl im Hero schaltet die Anmeldung um")
    void schnellstartRollenwahlFunktioniert() {
        try (BrowserContext context = browser.newContext();
             Page page = context.newPage()) {
            page.navigate(BASIS + "/");

            assertThat(page.locator("[data-quickstart-role='verein']").getAttribute("aria-pressed"))
                    .isEqualTo("true");
            page.locator("[data-quickstart-role='sponsor']").click();
            assertThat(page.locator("[data-quickstart-role='sponsor']").getAttribute("aria-pressed"))
                    .isEqualTo("true");
            assertThat(page.locator("#quickstart input[name='quickstartRole']").inputValue())
                    .isEqualTo("sponsor");
            page.locator("#quickstart-name").fill("Beispielorganisation");
            page.locator("#quickstart button[type='submit']").click();

            assertThat(page.url()).contains("?rolle=sponsor&name=Beispielorganisation#anmelden");
        }
    }

    private int mindestwert(int basis) {
        return (int) Math.ceil(basis * MINDESTANTEIL);
    }
}
