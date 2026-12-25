package ch.sponsorplatz.engagement.adapter.in.web;

import ch.sponsorplatz.engagement.application.CockpitService;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.OrganisationService;
import ch.sponsorplatz.organisation.OrganisationView;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import ch.sponsorplatz.shared.exception.NotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class CockpitController {

    private final CockpitService cockpitService;
    private final OrganisationService organisationService;
    private final CockpitZugriff zugriff;
    private final boolean kontakteAktiv;

    public CockpitController(
            CockpitService cockpitService,
            OrganisationService organisationService,
            CockpitZugriff zugriff,
            @Value("${sponsorplatz.funktion.kontakte:false}") boolean kontakteAktiv) {
        this.cockpitService = cockpitService;
        this.organisationService = organisationService;
        this.zugriff = zugriff;
        this.kontakteAktiv = kontakteAktiv;
    }

    @GetMapping("/organisationen/{orgSlug}/cockpit")
    public String anzeigen(@PathVariable String orgSlug, Authentication authentication, Model model) {
        OrganisationView sponsor = organisationService.findeViewNachSlug(orgSlug)
                .orElseThrow(() -> new NotFoundException("Organisation nicht gefunden."));
        if (sponsor.typ() != OrgTyp.UNTERNEHMEN
                || !zugriff.darfSehen(sponsor.id(), authentication)) {
            throw new NotFoundException("Organisation nicht gefunden.");
        }

        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "cockpit");
        model.addAttribute("org", sponsor);
        model.addAttribute("cockpit", cockpitService.findeFuerSponsor(sponsor.id(), kontakteAktiv));
        model.addAttribute("kontakteAktiv", kontakteAktiv);
        return "engagement/cockpit";
    }
}
