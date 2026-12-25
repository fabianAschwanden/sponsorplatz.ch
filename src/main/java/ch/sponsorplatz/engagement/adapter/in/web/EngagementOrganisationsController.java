package ch.sponsorplatz.engagement.adapter.in.web;

import ch.sponsorplatz.engagement.application.EngagementAbfragen;
import ch.sponsorplatz.engagement.application.EngagementAnsicht;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungAnsicht;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungService;
import ch.sponsorplatz.engagement.application.EngagementSchaufensterDienst;
import ch.sponsorplatz.engagement.application.EngagementSchaufensterPflegeAnsicht;
import ch.sponsorplatz.organisation.AccessControl;
import ch.sponsorplatz.organisation.OrganisationService;
import ch.sponsorplatz.organisation.OrganisationView;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import ch.sponsorplatz.shared.exception.NotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import jakarta.validation.Valid;

import java.util.List;
import java.util.UUID;

@Controller
@RequestMapping("/organisationen/{orgSlug}/engagements")
public class EngagementOrganisationsController {

    private final EngagementAbfragen engagementAbfragen;
    private final EngagementBeteiligungService beteiligungen;
    private final EngagementSchaufensterDienst schaufenster;
    private final OrganisationService organisationService;
    private final AccessControl accessControl;

    public EngagementOrganisationsController(EngagementAbfragen engagementAbfragen,
                                              EngagementBeteiligungService beteiligungen,
                                              EngagementSchaufensterDienst schaufenster,
                                              OrganisationService organisationService,
                                              AccessControl accessControl) {
        this.engagementAbfragen = engagementAbfragen;
        this.beteiligungen = beteiligungen;
        this.schaufenster = schaufenster;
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
                .filter(e -> istVerwaltung(auth)
                        || e.vereinId().equals(org.id())
                        || e.sponsorId().equals(org.id())
                        || beteiligungen.istSichtbarFuerOrganisation(engagementId, org.id()))
                .orElseThrow(() -> new NotFoundException("Engagement nicht gefunden."));
        boolean verwaltung = istVerwaltung(auth);
        boolean verein = engagement.vereinId().equals(org.id());
        List<EngagementBeteiligungAnsicht> beteiligungsAnsichten =
                beteiligungen.findeAnsichten(engagementId, org.id(), verwaltung);
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "engagements");
        model.addAttribute("org", org);
        model.addAttribute("engagement", engagement);
        model.addAttribute("beteiligungen", beteiligungsAnsichten);
        model.addAttribute("zeigeHauptbetrag", verwaltung || verein || engagement.sponsorId().equals(org.id()));
        boolean darfEinladen = verein && accessControl.kannOrgEditieren(org.id(), auth);
        model.addAttribute("darfBeteiligungEinladen", darfEinladen);
        boolean darfSchaufensterPflegen = verein
                && org.status() != null
                && org.status().istSichtbar()
                && accessControl.kannOrgEditieren(org.id(), auth);
        model.addAttribute("darfSchaufensterPflegen", darfSchaufensterPflegen);
        if (darfSchaufensterPflegen && !model.containsAttribute("schaufensterForm")) {
            EngagementSchaufensterPflegeAnsicht pflegeAnsicht = schaufenster.findePflegeAnsicht(engagementId)
                    .orElseThrow(() -> new NotFoundException("Engagement nicht gefunden."));
            model.addAttribute("schaufensterForm", EngagementSchaufensterForm.von(pflegeAnsicht));
        }
        if (darfEinladen) {
            List<ch.sponsorplatz.engagement.application.EngagementBeteiligungGegenleistungTyp> katalog =
                    beteiligungen.katalog();
            model.addAttribute("moeglicheSponsoren",
                    beteiligungen.findeMoeglicheSponsoren(engagementId, org.id(), auth.getName()));
            model.addAttribute("beteiligungForm", EngagementBeteiligungForm.fuerKatalog(katalog));
            model.addAttribute("gegenleistungKatalog", katalog);
        }
        return "engagement/organisations-detail";
    }

    @PostMapping("/{engagementId}/schaufenster")
    public String speichereSchaufenster(
            @PathVariable String orgSlug,
            @PathVariable UUID engagementId,
            @Valid @ModelAttribute("schaufensterForm") EngagementSchaufensterForm form,
            BindingResult binding,
            Authentication auth,
            Model model,
            RedirectAttributes redirect) {
        OrganisationView org = findeBerechtigteOrganisation(orgSlug, auth);
        EngagementAnsicht engagement = engagementAbfragen.findeNachId(engagementId)
                .filter(e -> e.vereinId().equals(org.id()))
                .filter(e -> org.status() != null && org.status().istSichtbar())
                .filter(e -> accessControl.kannOrgEditieren(org.id(), auth))
                .orElseThrow(() -> new NotFoundException("Engagement nicht gefunden."));
        if (binding.hasErrors()) {
            return detail(orgSlug, engagementId, auth, model);
        }
        if (!schaufenster.speichere(
                engagement.id(),
                form.isFreigegeben(),
                form.getBringtVerein(),
                form.getBringtSponsor(),
                form.getBringtMitglieder())) {
            throw new NotFoundException("Engagement nicht gefunden.");
        }
        redirect.addFlashAttribute("schaufensterGespeichert", true);
        return "redirect:/organisationen/" + orgSlug + "/engagements/" + engagementId;
    }

    private static boolean istVerwaltung(Authentication auth) {
        return auth != null && auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_PLATFORM_ADMIN"::equals);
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
