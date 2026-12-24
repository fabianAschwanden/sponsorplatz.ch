package ch.sponsorplatz.e2e;

import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteAblage;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteService;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.ColorScheme;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT,
        properties = "server.port=18089")
@ActiveProfiles({"dev", "funktionen-an"})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class VorteilsseiteFallbackA11yIT {

    private static final String AXE_RESOURCE = "/a11y/axe.min.js";
    private static final List<String> BLOCKING_IMPACTS = List.of("serious", "critical");

    @MockitoBean
    private VorteilsseiteAblage ablage;

    @Value("${server.port:18089}")
    private int port;

    private Playwright playwright;
    private Browser browser;
    private String axeSource;

    @BeforeAll
    void browserStarten() throws IOException {
        when(ablage.findeNachKurzlink(VorteilsseiteService.BEISPIEL_KURZLINK))
                .thenReturn(Optional.empty());
        playwright = Playwright.create();
        browser = playwright.chromium().launch();
        try (var in = getClass().getResourceAsStream(AXE_RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("axe.min.js fehlt im Classpath unter " + AXE_RESOURCE);
            }
            axeSource = new String(in.readAllBytes());
        }
    }

    @AfterAll
    void browserSchliessen() {
        if (browser != null) browser.close();
        if (playwright != null) playwright.close();
    }

    @Test
    @DisplayName("Der statische Rückfall der Beispielseite fliesst um und bleibt WCAG-2.1-AA-zugänglich")
    void statischerRueckfallIstAufHandyUndDesktopZugaenglich() {
        for (int breite : List.of(320, 360, 1280)) {
            for (ColorScheme farbschema : List.of(ColorScheme.LIGHT, ColorScheme.DARK)) {
                try (BrowserContext context = browser.newContext(new Browser.NewContextOptions()
                        .setViewportSize(breite, 800)
                        .setColorScheme(farbschema));
                     Page page = context.newPage()) {
                    page.navigate("http://localhost:" + port + "/kunde/");
                    assertThat(page.locator(".badge-pilot").innerText().toLowerCase()).contains("beispiel");
                    assertThat((Boolean) page.evaluate(
                            "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
                            .as("Der statische Rückfall darf bei %d px und %s nicht horizontal scrollen",
                                    breite, farbschema)
                            .isTrue();
                    pruefeAxe(page, "/kunde/-fallback-" + breite + "-" + farbschema.name());
                }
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
        List<Map<String, Object>> critical = violations.stream()
                .filter(violation -> BLOCKING_IMPACTS.contains((String) violation.get("impact")))
                .toList();
        assertThat(critical)
                .as("Seite %s hat WCAG-2.1-AA-Verstösse", pfad)
                .isEmpty();
    }
}
