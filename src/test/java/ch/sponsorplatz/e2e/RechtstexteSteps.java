package ch.sponsorplatz.e2e;

import ch.sponsorplatz.shared.config.OeffentlichProperties;
import com.microsoft.playwright.Response;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

public class RechtstexteSteps {

    @Autowired private E2EContext ctx;

    private final OeffentlichProperties properties = new OeffentlichProperties();
    private final Map<String, Integer> status = new LinkedHashMap<>();
    private final Map<String, String> titel = new LinkedHashMap<>();

    @Angenommen("der öffentliche Modus ist aktiviert")
    public void oeffentlicherModusIstAktiviert() {
        properties.setOeffentlich(true);
    }

    @Wenn("keine Betreiberangaben gesetzt sind")
    public void keineBetreiberangabenGesetztSind() {
        properties.getBetreiber().setName(" ");
        properties.getBetreiber().setAnschrift("\n\t");
    }

    @Dann("wird der öffentliche Start mit einer klaren Meldung gesperrt")
    public void oeffentlicherStartWirdGesperrt() {
        try {
            properties.pruefeOeffentlichschaltung();
            throw new AssertionError("Der öffentliche Start hätte gesperrt werden müssen.");
        } catch (IllegalStateException ex) {
            assertThat(ex.getMessage())
                    .contains("Öffentlichschaltung gesperrt")
                    .contains("SPONSORPLATZ_BETREIBER_NAME")
                    .contains("SPONSORPLATZ_BETREIBER_ANSCHRIFT");
        }
    }

    @Angenommen("ich bin nicht angemeldet")
    public void ichBinNichtAngemeldet() {
        assertThat(ctx.getBrowserContext().cookies()).isEmpty();
    }

    @Wenn("ich Impressum und Datenschutz aufrufe")
    public void ichRufeRechtsseitenAuf() {
        for (String pfad : new String[]{"/impressum", "/datenschutz"}) {
            Response antwort = ctx.getPage().navigate(ctx.getBaseUrl() + pfad);
            assertThat(antwort).as("Antwort für %s", pfad).isNotNull();
            status.put(pfad, antwort.status());
            titel.put(pfad, ctx.getPage().locator("h1").innerText());
        }

        ctx.getPage().navigate(ctx.getBaseUrl() + "/#impressum");
        ctx.getPage().waitForURL("**/impressum");
        status.put("#impressum", ctx.getPage().url().endsWith("/impressum") ? 200 : 0);

        ctx.getPage().navigate(ctx.getBaseUrl() + "/#datenschutzerklaerung");
        ctx.getPage().waitForURL("**/datenschutz");
        status.put("#datenschutzerklaerung", ctx.getPage().url().endsWith("/datenschutz") ? 200 : 0);

        ctx.getPage().navigate(ctx.getBaseUrl() + "/#anmelden");
        status.put("#anmelden", ctx.getPage().url().endsWith("/#anmelden") ? 200 : 0);
    }

    @Dann("sind beide Rechtsseiten ohne Anmeldung erreichbar und die alten Anker funktionieren")
    public void beideRechtsseitenSindErreichbar() {
        assertThat(status).containsEntry("/impressum", 200).containsEntry("/datenschutz", 200)
                .containsEntry("#impressum", 200)
                .containsEntry("#datenschutzerklaerung", 200)
                .containsEntry("#anmelden", 200);
        assertThat(titel).containsEntry("/impressum", "Impressum")
                .containsEntry("/datenschutz", "Datenschutzerklärung");
    }
}
