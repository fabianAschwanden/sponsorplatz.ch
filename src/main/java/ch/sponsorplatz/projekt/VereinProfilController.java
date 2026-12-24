package ch.sponsorplatz.projekt;

import ch.sponsorplatz.organisation.OrganisationService;
import ch.sponsorplatz.organisation.AccessControl;
import ch.sponsorplatz.organisation.OrganisationView;
import ch.sponsorplatz.region.application.StufenPruefung;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import ch.sponsorplatz.shared.exception.NotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Öffentliche Vereinsprofile — ohne Login erreichbar.
 */
@Controller
@RequestMapping("/vereine")
public class VereinProfilController {

    private final OrganisationService orgService;
    private final ProjektService projektService;
    private final AccessControl accessControl;
    private final EventService eventService;
    private final StufenPruefung stufenPruefung;

    public VereinProfilController(OrganisationService orgService, ProjektService projektService,
                                  AccessControl accessControl, EventService eventService,
                                  StufenPruefung stufenPruefung) {
        this.orgService = orgService;
        this.projektService = projektService;
        this.accessControl = accessControl;
        this.eventService = eventService;
        this.stufenPruefung = stufenPruefung;
    }

    @GetMapping("/{slug}")
    public String profil(@PathVariable String slug, Authentication auth, Model model) {
        if (!accessControl.kannOrgSehenNachSlug(slug, auth)) {
            throw new NotFoundException("Verein nicht gefunden: " + slug);
        }
        OrganisationView org = orgService.findeViewNachSlug(slug)
                .orElseThrow(() -> new NotFoundException("Verein nicht gefunden: " + slug));
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "vereine");
        model.addAttribute("org", org);
        model.addAttribute("projekte", projektService.findeOeffentlicheViewsNachOrg(org.id()));
        model.addAttribute("regionName", stufenPruefung.findeRegionNameZuPlz(org.postleitzahl()).orElse(null));
        model.addAttribute("naechsterAnlass", eventService.findeNaechstenViewNachOrg(org.id()).orElse(null));
        return "projekt/verein-profil";
    }
}
