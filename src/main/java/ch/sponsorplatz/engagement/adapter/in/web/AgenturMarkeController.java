package ch.sponsorplatz.engagement.adapter.in.web;

import ch.sponsorplatz.engagement.application.AgenturMarkeService;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import ch.sponsorplatz.shared.exception.NotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class AgenturMarkeController {

    private final AgenturMarkeService agenturMarkeService;
    private final boolean kontakteAktiv;

    public AgenturMarkeController(
            AgenturMarkeService agenturMarkeService,
            @Value("${sponsorplatz.funktion.kontakte:false}") boolean kontakteAktiv) {
        this.agenturMarkeService = agenturMarkeService;
        this.kontakteAktiv = kontakteAktiv;
    }

    @GetMapping("/organisationen/{slug}/agentur")
    public String anzeigen(@PathVariable String slug, Authentication authentication, Model model) {
        var uebersicht = agenturMarkeService.findeAgentur(slug, authentication.getName(), kontakteAktiv)
                .orElseThrow(() -> new NotFoundException("Organisation nicht gefunden."));
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "cockpit");
        model.addAttribute(ModelAttributeNames.AGENTUR_UEBERSICHT, uebersicht);
        return "engagement/agentur";
    }
}
