package ch.sponsorplatz.projekt;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import ch.sponsorplatz.shared.config.OeffentlichProperties;

@Controller
public class RobotsTxtController {

    private static final List<String> ANMELDEBEREICHE = List.of(
        "/dashboard",
        "/admin",
        "/organisationen",
        "/marktplatz",
        "/paketsuche",
        "/crm",
        "/anfragen",
        "/aufgaben",
        "/einstellungen",
        "/watchlist",
        "/meine-projekte",
        "/benachrichtigungen",
        "/onboarding",
        "/support",
        "/hilfe",
        "/statistiken",
        "/sponsor/",
        "/marken",
        "/fuer-marken",
        "/readyz"
    );

    private final OeffentlichProperties oeffentlichProperties;
    private final String basisUrl;

    public RobotsTxtController(
            OeffentlichProperties oeffentlichProperties,
            @Value("${sponsorplatz.basis-url:http://localhost:8080}") String basisUrl) {
        this.oeffentlichProperties = oeffentlichProperties;
        this.basisUrl = basisUrl.replaceAll("/+$", "");
    }

    @GetMapping(value = "/robots.txt", produces = "text/plain;charset=UTF-8")
    @ResponseBody
    public String robotsTxt() {
        StringBuilder robots = new StringBuilder("User-agent: *\n");
        if (!oeffentlichProperties.isOeffentlich()) {
            return robots.append("Disallow: /\n").toString();
        }

        robots.append("Allow: /\n");
        for (String bereich : ANMELDEBEREICHE) {
            robots.append("Disallow: ").append(bereich).append('\n');
        }
        robots.append("Sitemap: ").append(basisUrl).append("/sitemap.xml\n");
        return robots.toString();
    }
}
