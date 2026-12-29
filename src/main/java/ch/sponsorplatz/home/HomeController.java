package ch.sponsorplatz.home;

import ch.sponsorplatz.engagement.EngagementService;
import ch.sponsorplatz.engagement.StartseitenTeaser;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Startseite und einfache Public-Routen.
 *
 * <p>Die Startseite zeigt — auch anonym — einen Engagement-Teaser: die neuesten
 * öffentlichen Sponsorings (angenommene Anfragen) als Beleg dafür, dass auf der
 * Plattform real gefördert wird. Verlinkt in die Marken-Schaufenster.
 */
@Controller
public class HomeController {

    /** Wie viele Engagements der Startseiten-Teaser höchstens zeigt. */
    private static final int ANZAHL_TEASER = 6;

    private final EngagementService engagementService;
    private final String basisUrl;

    public HomeController(
            EngagementService engagementService,
            @Value("${sponsorplatz.basis-url:http://localhost:8080}") String basisUrl) {
        this.engagementService = engagementService;
        this.basisUrl = basisUrl.replaceAll("/+$", "");
    }

    @GetMapping("/index.html")
    public void alteStartseiteWeiterleiten(HttpServletRequest request, HttpServletResponse response) {
        leiteDauerhaftWeiter("/", request, response);
    }

    @GetMapping("/kunde/index.html")
    public void alteVorteilsseiteWeiterleiten(HttpServletRequest request, HttpServletResponse response) {
        leiteDauerhaftWeiter("/kunde/", request, response);
    }

    private void leiteDauerhaftWeiter(
            String ziel, HttpServletRequest request, HttpServletResponse response) {
        String abfrage = request.getQueryString();
        response.setStatus(HttpStatus.MOVED_PERMANENTLY.value());
        response.setHeader(HttpHeaders.LOCATION, abfrage == null ? ziel : ziel + "?" + abfrage);
    }

    @GetMapping("/")
    public String index(
            @RequestParam(required = false) String rolle,
            @RequestParam(required = false) String name,
            HttpServletRequest request,
            Model model) {
        Object csrfAttribute = request.getAttribute(CsrfToken.class.getName());
        if (csrfAttribute instanceof CsrfToken csrfToken) {
            // Resolve the deferred token before Thymeleaf flushes this long page.
            csrfToken.getToken();
        }
        StartseitenTeaser teaser = engagementService.findeStartseitenEngagements(null, ANZAHL_TEASER);
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "home");
        model.addAttribute("featuredEngagements", teaser.engagements());
        model.addAttribute("teaserVorhanden", teaser.vorhanden());
        model.addAttribute("rolle", "sponsor".equalsIgnoreCase(rolle) ? "sponsor" : "verein");
        model.addAttribute("name", name == null ? "" : name.substring(0, Math.min(name.length(), 150)));
        return "home/index";
    }

    @GetMapping("/sponsoren")
    public String sponsoren(Model model) {
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "sponsoren");
        return "home/sponsoren";
    }

    @GetMapping("/so-funktioniert-es")
    public String soFunktioniertEs(Model model) {
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "so-funktioniert-es");
        model.addAttribute("kanonischeAdresse", basisUrl + "/so-funktioniert-es");
        model.addAttribute("vorschauBildAdresse", basisUrl + "/video/sponsorplatz-demo-poster.jpg");
        return "home/so-funktioniert-es";
    }
}
