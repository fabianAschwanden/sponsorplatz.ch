package ch.sponsorplatz.e2e;

import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import ch.sponsorplatz.pilotanfrage.domain.PilotEinwilligungstext;
import com.microsoft.playwright.Page;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

public class StartseiteSteps {

    @Autowired private E2EContext ctx;
    @Autowired private JdbcTemplate jdbc;

    @Angenommen("ich öffne die Startseite mit der Rolle {string}")
    public void oeffneStartseite(String rolle) {
        assertThat(rolle).isIn("verein", "sponsor");
        ctx.getPage().navigate(ctx.getBaseUrl() + "/?rolle=" + rolle + "&name=Beispielorganisation");
    }

    @Angenommen("ich öffne die Sponsorenseite")
    public void oeffneSponsorenseite() {
        ctx.getPage().navigate(ctx.getBaseUrl() + "/sponsoren");
    }

    @Dann("zeigt die Startseite Vereinsinhalte mit einem Anmeldeort")
    public void startseiteZeigtVereinsinhalteMitEinemAnmeldeort() {
        Page page = ctx.getPage();
        assertThat(page.locator("form").count()).isEqualTo(1);
        assertThat(page.locator("form").getAttribute("action")).endsWith("/pilot");
        assertThat(page.locator("a[href='#anmelden']").count()).isEqualTo(1);
        assertThat(page.locator("a[href*='rolle=']").count()).isZero();
        assertThat(page.locator("#sponsoren").count()).isZero();
        assertThat(page.locator("#demo-search").count()).isZero();
        assertThat(page.locator("#hero [name='rolle-auswahl']").count()).isZero();
    }

    @Dann("führt die Sponsorenseite mit einem Link zur Sponsor-Anmeldung")
    public void sponsorenseiteFuehrtMitEinemLinkZurAnmeldung() {
        Page page = ctx.getPage();
        assertThat(page.locator("form").count()).isZero();
        assertThat(page.locator("#demo-search").count()).isEqualTo(1);
        assertThat(page.locator("a[href='/?rolle=sponsor#anmelden']").count()).isEqualTo(1);
    }

    @Dann("ist die Sponsorrolle auf der Startseite ausgewählt")
    public void sponsorrolleIstAusgewaehlt() {
        Page page = ctx.getPage();
        assertThat(page.locator("input[name='rolle']").inputValue()).isEqualTo("SPONSOR");
        assertThat(page.locator("#organisation").inputValue()).isEqualTo("Beispielorganisation");
        assertThat(page.locator("#sponsor-art").isVisible()).isTrue();
    }

    @SuppressWarnings("unchecked")
    @Dann("werden die Startseiten-Ressourcen lokal geladen")
    public void startseitenRessourcenWerdenLokalGeladen() {
        List<String> urls = (List<String>) ctx.getPage().evaluate(
                "() => [...document.querySelectorAll('script[src], link[href]')]"
                        + ".map(element => element.getAttribute('src') || element.getAttribute('href'))");

        assertThat(urls).isNotEmpty().allMatch(url -> url.startsWith("/"));
    }

    @Wenn("ich eine Startseiten-Pilot-Anfrage absende")
    public void sendeStartseitenAnfrage() {
        Page page = ctx.getPage();
        String email = ctx.eindeutigeEmail("startseite");
        page.locator("#organisation").fill("Beispielorganisation");
        page.locator("#sponsor-art").selectOption("AGENTUR");
        page.locator("#plz").fill("8000");
        page.locator("#ort").fill("Beispielort");
        page.locator("[data-next='1']").click();
        page.locator("[data-next='2']").click();
        page.locator("#vorname").fill("Beispiel");
        page.locator("#nachname").fill("Kontakt");
        page.locator("#email").fill(email);
        page.locator("#einwilligung").check();
        ctx.getDaten().put("startseiteEmail", email);

        page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Pilotplatz anfragen")).click();
        page.waitForURL("**/pilot/bestaetigung");
    }

    @Dann("sind die Startseiten-Anfrage und ihre Einwilligung gespeichert")
    public void anfrageUndEinwilligungSindGespeichert() {
        Map<String, Object> anfrage = jdbc.queryForMap(
                "select id, einwilligung_id from pilot_anfrage where email = ?",
                ctx.<String>daten("startseiteEmail"));
        Map<String, Object> einwilligung = jdbc.queryForMap(
                "select wortlaut from einwilligung where id = ?",
                anfrage.get("einwilligung_id"));

        assertThat(einwilligung.get("wortlaut"))
                .isEqualTo(PilotEinwilligungstext.vollstaendig(PilotAnfrageRolle.SPONSOR));
        assertThat(jdbc.queryForObject(
                "select count(*) from formular_drosselung where formular = 'PILOT'",
                Integer.class)).isPositive();
    }

    @Dann("sind Baukasten, Suche und Cockpit als Beispiel gekennzeichnet")
    public void demosSindAlsBeispieleGekennzeichnet() {
        Page page = ctx.getPage();
        assertThat(page.locator(".builder-preview .sample-label").innerText()).isEqualToIgnoringCase("Beispiel");
        page.navigate(ctx.getBaseUrl() + "/sponsoren");
        assertThat(page.locator(".search-demo .sample-label").innerText()).isEqualToIgnoringCase("Beispielsuche");
        assertThat(page.locator(".cockpit-preview .sample-label").innerText()).isEqualToIgnoringCase("Beispiel");
    }

    @Dann("ist die Freischaltungsreihenfolge auf der Startseite beschrieben")
    public void freischaltungsreihenfolgeIstBeschrieben() {
        String text = ctx.getPage().locator("#ablauf").innerText();
        int profil = text.indexOf("Profil, Pakete und Vorteilsseite");
        int suche = text.indexOf("Suche und Anfragen");
        int cockpit = text.indexOf("Cockpit und Anlass-Seiten");
        assertThat(profil).isGreaterThanOrEqualTo(0);
        assertThat(suche).isGreaterThan(profil);
        assertThat(cockpit).isGreaterThan(suche);
    }

    @SuppressWarnings("unchecked")
    @Dann("hat die Startseite bei axe keine kritischen Zugänglichkeitsbefunde")
    public void startseiteHatKeineKritischenAxeBefunde() throws IOException {
        Page page = ctx.getPage();
        page.addScriptTag(new Page.AddScriptTagOptions().setContent(ladeAxe()));
        List<Map<String, Object>> verstoesse = (List<Map<String, Object>>) page.evaluate(
                "async () => { const r = await axe.run({"
                        + " runOnly: { type: 'tag', values: "
                        + "['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa'] }"
                        + " }); return r.violations.filter(v => "
                        + "['serious', 'critical'].includes(v.impact)); }");

        assertThat(verstoesse).isEmpty();
    }

    private String ladeAxe() throws IOException {
        try (var in = getClass().getResourceAsStream("/a11y/axe.min.js")) {
            if (in == null) {
                throw new IllegalStateException("axe.min.js fehlt im Test-Classpath.");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
