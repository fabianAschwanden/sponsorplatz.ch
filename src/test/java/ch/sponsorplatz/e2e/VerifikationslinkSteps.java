package ch.sponsorplatz.e2e;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import com.microsoft.playwright.Page;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

public class VerifikationslinkSteps {

    private static final String PASSWORT = "Verifikations-Passwort-2026!";
    private static final Pattern TOKEN_LINK =
            Pattern.compile("href=\"[^\"]*/verifizieren\\?token=([a-fA-F0-9]{64})\"");

    @Autowired private E2EContext ctx;
    @Autowired private AppUserRepository benutzer;
    @Autowired private PasswordEncoder passwortEncoder;
    @Autowired private E2EMailCaptureConfig.CapturingMailVersand mails;

    @Angenommen("ein aktives Konto mit abgelaufenem Bestätigungslink besteht")
    public void aktivesKontoMitAbgelaufenemLink() {
        String email = ctx.eindeutigeEmail("verifizierung");
        String alterToken = UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setAnzeigename("Beispielkontakt");
        user.setPasswortHash(passwortEncoder.encode(PASSWORT));
        user.setVerifikationsToken(alterToken);
        user.setTokenGueltigBis(Instant.now().minus(Duration.ofHours(1)));
        benutzer.saveAndFlush(user);
        ctx.getDaten().put("verifikationsEmail", email);
        ctx.getDaten().put("alterVerifikationsToken", alterToken);
    }

    @Wenn("die Person einen neuen Bestätigungslink anfordert")
    public void fordereNeuenLinkAn() {
        Page page = ctx.getPage();
        mails.leere();
        page.navigate(ctx.getBaseUrl() + "/verifizieren?token="
                + ctx.<String>daten("alterVerifikationsToken"));
        assertThat(page.locator("label[for=email]").isVisible()).isTrue();
        page.locator("#email").fill(ctx.<String>daten("verifikationsEmail"));
        page.locator("form[action='/verifizieren'] button[type=submit]").click();
        assertThat(page.locator("[role=status]").innerText())
                .contains("Falls zu dieser Adresse ein unbestätigtes Konto besteht");

        await().atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(mails.nachrichten()).hasSize(1));
        Matcher matcher = TOKEN_LINK.matcher(mails.nachrichten().getFirst().inhalt());
        assertThat(matcher.find()).isTrue();
        ctx.getDaten().put("neuerVerifikationsToken", matcher.group(1));
    }

    @Dann("ist der alte Link ungültig und der neue Link bestätigt das Konto")
    public void alteUndNeueLinksWerdenGeprueft() {
        Page page = ctx.getPage();
        page.navigate(ctx.getBaseUrl() + "/verifizieren?token="
                + ctx.<String>daten("alterVerifikationsToken"));
        assertThat(page.locator("[role=alert]").innerText())
                .contains("Bestätigungslink ist ungültig");
        assertThat(page.locator("label[for=email]").isVisible()).isTrue();

        page.navigate(ctx.getBaseUrl() + "/verifizieren?token="
                + ctx.<String>daten("neuerVerifikationsToken"));
        assertThat(page.locator("h1").innerText()).contains("E-Mail bestätigt");
    }

    @Dann("die Person kann sich danach anmelden")
    public void personKannSichDanachAnmelden() {
        Page page = ctx.getPage();
        page.navigate(ctx.getBaseUrl() + "/login");
        page.locator("#username").fill(ctx.<String>daten("verifikationsEmail"));
        page.locator("#password").fill(PASSWORT);
        page.locator("button[type=submit]").first().click();
        page.waitForFunction("() => !location.pathname.endsWith('/login')");
        assertThat(page.url()).doesNotContain("/login?error");
    }
}
