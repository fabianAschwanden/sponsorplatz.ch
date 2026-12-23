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

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT,
        properties = "server.port=18088")
@ActiveProfiles({"dev", "funktionen-an"})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class VorteilsseiteAbnahmeIT {

    private static final String BASIS = "http://localhost:18088";
    private static final Map<String, Messwert> VORLAGE = new LinkedHashMap<>(Map.ofEntries(
            Map.entry("hero", new Messwert(71, 4, 2)),
            Map.entry("karte", new Messwert(98, 8, 0)),
            Map.entry("vorteile", new Messwert(229, 5, 0)),
            Map.entry("weg", new Messwert(36, 2, 0)),
            Map.entry("einloesen", new Messwert(141, 4, 0)),
            Map.entry("beratung", new Messwert(220, 10, 3)),
            Map.entry("anlass", new Messwert(97, 1, 0)),
            Map.entry("aktuell", new Messwert(70, 0, 3)),
            Map.entry("weitergeben", new Messwert(146, 12, 3)),
            Map.entry("fragen", new Messwert(97, 16, 14)),
            Map.entry("hinweis", new Messwert(102, 1, 0))));
    private static final String[] ABSCHNITTE = {
            "hero", "karte", "vorteile", "weg", "einloesen", "beratung",
            "anlass", "aktuell", "weitergeben", "fragen", "hinweis"
    };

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
    @DisplayName("/kunde und /kunde/ sind öffentlich, lokal und noindex")
    void beideAdressenSindOeffentlichUndNoindex() {
        try (BrowserContext context = browser.newContext();
             Page page = context.newPage()) {
            var externeAnfragen = new java.util.ArrayList<String>();
            page.onRequest(request -> {
                if (!request.url().startsWith(BASIS)) externeAnfragen.add(request.url());
            });
            for (String pfad : new String[]{"/kunde", "/kunde/"}) {
                var response = page.navigate(BASIS + pfad);
                assertThat(response.status()).isEqualTo(200);
                assertThat(response.headerValue("X-Robots-Tag")).isEqualTo("noindex, nofollow");
                assertThat(page.locator("meta[name=robots]").getAttribute("content"))
                        .isEqualTo("noindex, nofollow");
                assertThat(page.locator(".badge-pilot").innerText().toLowerCase()).contains("beispiel");
                assertThat(page.locator("#anfrage").getAttribute("action")).isNull();
                assertThat((Boolean) page.evaluate(
                        "() => [...document.querySelectorAll('script[src],link[rel=stylesheet]')]"
                                + ".every(e => new URL(e.src || e.href, location.href).origin === location.origin)"))
                        .isTrue();
            }
            assertThat(externeAnfragen).isEmpty();
        }
    }

    @Test
    @DisplayName("Die Deep-Links wählen den Weg und öffnen das Teilen-Kit")
    void deepLinksFunktionierenWieInDerVorlage() {
        try (BrowserContext context = browser.newContext();
             Page page = context.newPage()) {
            page.navigate(BASIS + "/kunde/?kunde=ja");
            assertThat(page.locator("html").getAttribute("data-kunde")).isEqualTo("ja");
            assertThat(page.locator("#w-ja").isChecked()).isTrue();
            assertThat(page.locator("#einloesen").isVisible()).isTrue();
            assertThat(page.locator("#beratung").isVisible()).isFalse();
            assertThat(page.evaluate("() => location.search")).isEqualTo("");

            page.navigate(BASIS + "/kunde/?kunde=nein");
            assertThat(page.locator("html").getAttribute("data-kunde")).isEqualTo("nein");
            assertThat(page.locator("#w-nein").isChecked()).isTrue();
            assertThat(page.locator("#einloesen").isVisible()).isFalse();
            assertThat(page.locator("#beratung").isVisible()).isTrue();
            assertThat(page.evaluate("() => location.search")).isEqualTo("");

            page.navigate(BASIS + "/kunde/?fuer=vorstand");
            assertThat(page.locator("#kit").evaluate("details => details.open")).isEqualTo(true);
        }
    }

    @Test
    @DisplayName("Das Formular zeigt nur eine lokale Vorschau und sendet nichts")
    void formularUebermitteltKeineAngaben() {
        try (BrowserContext context = browser.newContext();
             Page page = context.newPage()) {
            page.navigate(BASIS + "/kunde/?kunde=nein");
            String adresse = page.url();
            var requests = new java.util.ArrayList<String>();
            page.onRequest(request -> requests.add(request.method() + " " + request.url()));

            page.locator("#b-vorname").fill("Beispiel");
            page.locator("#b-nachname").fill("Mitglied");
            page.locator("#b-telefon").fill("079 123 45 67");
            page.locator("#b-einwilligung").check();
            page.locator("#b-senden").click();

            assertThat(page.url()).isEqualTo(adresse);
            assertThat(page.locator("#b-erfolg").isVisible()).isTrue();
            assertThat(page.locator(".s-vorschau").first().innerText())
                    .contains("Diese Anfrage wurde nicht übermittelt");
            assertThat(requests).isEmpty();
        }
    }

    @Test
    @DisplayName("Jeder Abschnitt behält mindestens 90 Prozent der Vorlagenwörter, Bedienelemente und SVG")
    void abschnitteBleibenNaheAnDerVorlage() {
        try (BrowserContext context = browser.newContext();
             Page page = context.newPage()) {
            page.navigate(BASIS + "/kunde/?fuer=vorstand");
            for (String abschnitt : ABSCHNITTE) {
                Messwert vorher = VORLAGE.get(abschnitt);
                Messwert aktuell = messe(page, abschnitt);
                assertThat(aktuell.woerter()).as("%s Wortzahl, Vorlage: %s", abschnitt, vorher.woerter())
                        .isGreaterThanOrEqualTo(mindestwert(vorher.woerter()));
                assertThat(aktuell.bedienelemente())
                        .as("%s Bedienelemente, Vorlage: %s", abschnitt, vorher.bedienelemente())
                        .isGreaterThanOrEqualTo(mindestwert(vorher.bedienelemente()));
                assertThat(aktuell.svg()).as("%s SVG, Vorlage: %s", abschnitt, vorher.svg())
                        .isGreaterThanOrEqualTo(mindestwert(vorher.svg()));
                System.out.printf("%s: %s → %s Wörter; %s → %s Bedienelemente; %s → %s SVG%n",
                        abschnitt, vorher.woerter(), aktuell.woerter(),
                        vorher.bedienelemente(), aktuell.bedienelemente(), vorher.svg(), aktuell.svg());
            }
        }
    }

    private Messwert messe(Page page, String id) {
        String selector = id.equals("hero") ? ".hero" : "#" + id;
        Map<?, ?> messung = (Map<?, ?>) page.locator(selector).evaluate("""
                element => ({
                  woerter: element.innerText.trim().split(/\\s+/).filter(Boolean).length,
                  bedienelemente: element.querySelectorAll('a,button,input,select,textarea,summary').length,
                  svg: element.querySelectorAll('svg').length
                })
                """);
        return new Messwert(
                ((Number) messung.get("woerter")).intValue(),
                ((Number) messung.get("bedienelemente")).intValue(),
                ((Number) messung.get("svg")).intValue());
    }

    private int mindestwert(int vorher) {
        return (int) Math.ceil(vorher * 0.9);
    }

    private record Messwert(int woerter, int bedienelemente, int svg) {
    }
}
