package ch.sponsorplatz.lead.adapter.in.web;

import ch.sponsorplatz.lead.application.LeadService;
import ch.sponsorplatz.shared.config.Funktion;
import ch.sponsorplatz.shared.config.FunktionSchalter;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

import java.util.Locale;

@Controller
@Funktion(FunktionSchalter.Bereich.KONTAKTE)
public class LeadController {

    private final LeadService leads;

    public LeadController(LeadService leads) {
        this.leads = leads;
    }

    @GetMapping("/organisationen/{slug}/kontakte")
    public String liste(@PathVariable String slug, Authentication authentication, Model model) {
        model.addAttribute(ModelAttributeNames.LEAD_LISTE, leads.findeFuerOrganisation(slug, authentication.getName()));
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "organisationen");
        return "lead/liste";
    }

    @GetMapping("/widerruf/{token}")
    public String widerrufsformular(HttpServletResponse response) {
        setzeDeutschUndNoindex(response);
        return "lead/widerruf";
    }

    @PostMapping("/widerruf/{token}")
    public String widerrufe(
            @PathVariable String token, HttpServletRequest request, HttpServletResponse response) {
        setzeDeutschUndNoindex(response);
        if (!leads.widerrufe(token, request.getRemoteAddr())) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            return "shared/formular-drosselung";
        }
        return "lead/widerruf-ergebnis";
    }

    private void setzeDeutschUndNoindex(HttpServletResponse response) {
        LocaleContextHolder.setLocale(Locale.forLanguageTag("de-CH"));
        response.setHeader("X-Robots-Tag", "noindex, nofollow");
    }
}
