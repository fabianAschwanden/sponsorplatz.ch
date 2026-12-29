package ch.sponsorplatz.shared.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.net.URI;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.servlet.context-path=/kontext",
        "sponsorplatz.rate-limit.capacity=1",
        "sponsorplatz.rate-limit.window-seconds=3600",
        "spring.datasource.url=jdbc:h2:mem:request-matcher;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.jpa.show-sql=false"
})
@ActiveProfiles("dev")
class PfadvergleichWieSpringSecurityIT {

    private static final Pattern CSRF_TOKEN = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"");

    @LocalServerPort
    private int port;

    @Autowired
    private LoginBruteForceSchutz bruteForceSchutz;

    private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .cookieHandler(cookies)
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Test
    @DisplayName("RATE-06: Pfadvergleich wie Spring Security")
    void pfadvergleichWieSpringSecurity() throws IOException, InterruptedException {
        String email = "gesperrt@example.test";
        for (int versuch = 0; versuch < LoginBruteForceSchutz.MAX_VERSUCHE; versuch++) {
            bruteForceSchutz.fehlversuchRegistrieren(email);
        }

        String token = ladeCsrfToken();
        var antwort = client.send(
                loginAnfrage(email, token, gleichwertigerPfad("/kontext/login")),
                HttpResponse.BodyHandlers.ofString());

        assertThat(antwort.statusCode()).isEqualTo(302);
        URI location = URI.create(antwort.headers().firstValue("Location").orElseThrow());
        assertThat(location.getPath()).isEqualTo("/kontext/login");
        assertThat(location.getQuery()).startsWith("gesperrt=");

        email = "nicht-gesperrt@example.test";
        String tokenFuerWeitereAnfragen = ladeCsrfToken();
        var ersteAntwort = client.send(loginAnfrage(email, tokenFuerWeitereAnfragen, loginUri()),
                HttpResponse.BodyHandlers.ofString());
        var zweiteAntwort = client.send(
                loginAnfrage(email, tokenFuerWeitereAnfragen, gleichwertigerPfad("/kontext/login")),
                HttpResponse.BodyHandlers.ofString());

        assertThat(ersteAntwort.statusCode()).isNotEqualTo(429);
        assertThat(zweiteAntwort.statusCode()).isEqualTo(429);

        HttpRequest anfrageZweiterSchritt = HttpRequest.newBuilder(
                        gleichwertigerPfad("/kontext/login/2fa"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("code=000000&_csrf=ungueltig"))
                .build();
        var antwortZweiterSchritt = client.send(
                anfrageZweiterSchritt, HttpResponse.BodyHandlers.ofString());
        assertThat(antwortZweiterSchritt.statusCode()).isEqualTo(302);
        assertThat(URI.create(antwortZweiterSchritt.headers().firstValue("Location").orElseThrow())
                .getQuery()).isEqualTo("abgelaufen");
    }

    private URI loginUri() {
        return URI.create("http://localhost:" + port + "/kontext/login");
    }

    private URI gleichwertigerPfad(String pfad) {
        String[] abschnitte = pfad.split("/");
        int letzter = abschnitte.length - 1;
        String segment = abschnitte[letzter];
        abschnitte[letzter] = "%" + Integer.toHexString(segment.charAt(0)) + segment.substring(1);
        return URI.create("http://localhost:" + port + String.join("/", abschnitte));
    }

    private String ladeCsrfToken() throws IOException, InterruptedException {
        HttpResponse<String> antwort = client.send(
                HttpRequest.newBuilder(loginUri()).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        Matcher matcher = CSRF_TOKEN.matcher(antwort.body());
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private HttpRequest loginAnfrage(String email, String csrfToken, URI ziel) {
        String body = "username=" + java.net.URLEncoder.encode(email, StandardCharsets.UTF_8)
                + "&password=ungueltig&_csrf="
                + java.net.URLEncoder.encode(csrfToken, StandardCharsets.UTF_8);
        return HttpRequest.newBuilder(ziel)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }
}
