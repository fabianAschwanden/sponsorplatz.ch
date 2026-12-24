package ch.sponsorplatz.engagement.adapter.in.web;

import ch.sponsorplatz.engagement.application.EngagementAbfragen;
import ch.sponsorplatz.engagement.application.EngagementAnsicht;
import ch.sponsorplatz.organisation.AccessControl;
import ch.sponsorplatz.organisation.OrganisationService;
import ch.sponsorplatz.organisation.OrganisationView;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import ch.sponsorplatz.shared.exception.NotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;
import java.util.UUID;

@Controller
@RequestMapping("/organisationen/{orgSlug}/engagements")
public class EngagementOrganisationsController {

    private final EngagementAbfragen engagementAbfragen;
    private final OrganisationService organisationService;
    private final AccessControl accessControl;

    public EngagementOrganisationsController(EngagementAbfragen engagementAbfragen,
                                              OrganisationService organisationService,
                                              AccessControl accessControl) {
        this.engagementAbfragen = engagementAbfragen;
        this.organisationService = organisationService;
        this.accessControl = accessControl;
    }

    @GetMapping
    public String liste(@PathVariable String orgSlug, Authentication auth, Model model) {
        OrganisationView org = findeBerechtigteOrganisation(orgSlug, auth);
        List<EngagementAnsicht> engagements = engagementAbfragen.findeNachOrganisation(org.id());
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "engagements");
        model.addAttribute("org", org);
        model.addAttribute("engagements", engagements);
        return "engagement/organisations-liste";
    }

    @GetMapping("/{engagementId}")
    public String detail(@PathVariable String orgSlug,
                         @PathVariable UUID engagementId,
                         Authentication auth,
                         Model model) {
        OrganisationView org = findeBerechtigteOrganisation(orgSlug, auth);
        EngagementAnsicht engagement = engagementAbfragen.findeNachId(engagementId)
                .filter(e -> e.vereinId().equals(org.id()) || e.sponsorId().equals(org.id()))
                .orElseThrow(() -> new NotFoundException("Engagement nicht gefunden."));
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "engagements");
        model.addAttribute("org", org);
        model.addAttribute("engagement", engagement);
        return "engagement/organisations-detail";
    }

    private OrganisationView findeBerechtigteOrganisation(String slug, Authentication auth) {
        OrganisationView org = organisationService.findeViewNachSlug(slug)
                .orElseThrow(() -> new NotFoundException("Organisation nicht gefunden."));
        if (!accessControl.kannSponsorDatenSehen(org.id(), auth)) {
            throw new NotFoundException("Organisation nicht gefunden.");
        }
        return org;
    }
}
