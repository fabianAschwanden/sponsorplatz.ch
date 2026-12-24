package ch.sponsorplatz.organisation;

import ch.sponsorplatz.benutzer.AppUserService;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.UUID;

@Controller
@RequestMapping("/organisationen/{slug}/loeschauftrag")
public class OrganisationsLoeschauftragController {

    private final OrganisationsLoeschauftragService loeschauftragService;
    private final AppUserService appUserService;

    public OrganisationsLoeschauftragController(
            OrganisationsLoeschauftragService loeschauftragService,
            AppUserService appUserService) {
        this.loeschauftragService = loeschauftragService;
        this.appUserService = appUserService;
    }

    @GetMapping
    public String anzeigen(@PathVariable String slug, Authentication auth, Model model) {
        UUID userId = appUserService.findeIdNachEmail(auth.getName());
        OrganisationsLoeschauftragView vorschau = loeschauftragService.vorschau(slug, userId);
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "organisationen");
        model.addAttribute("loeschvorschau", vorschau);
        return "organisation/loeschauftrag";
    }

    @PostMapping
    public String anfordern(@PathVariable String slug,
                            @RequestParam(defaultValue = "false") boolean bestaetigung,
                            Authentication auth,
                            RedirectAttributes redirect) {
        if (!bestaetigung) {
            redirect.addFlashAttribute("fehlermeldungKey", "orgLoeschung.bestaetigungErforderlich");
            return "redirect:/organisationen/" + slug + "/loeschauftrag";
        }
        UUID userId = appUserService.findeIdNachEmail(auth.getName());
        try {
            loeschauftragService.fordereAn(slug, userId);
        } catch (OrganisationsLoeschauftragBereitsOffenException e) {
            redirect.addFlashAttribute("fehlermeldungKey", "orgLoeschung.bereitsOffen");
            return "redirect:/organisationen/" + slug + "/loeschauftrag";
        }
        redirect.addFlashAttribute(ModelAttributeNames.ERFOLGS_MELDUNG,
                "Der Löschauftrag wurde an die Verwaltung übermittelt.");
        return "redirect:/organisationen/" + slug;
    }
}
