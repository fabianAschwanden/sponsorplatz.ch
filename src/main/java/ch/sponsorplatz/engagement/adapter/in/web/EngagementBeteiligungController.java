package ch.sponsorplatz.engagement.adapter.in.web;

import ch.sponsorplatz.engagement.application.EngagementBeteiligungService;
import ch.sponsorplatz.organisation.AccessControl;
import ch.sponsorplatz.organisation.OrganisationService;
import ch.sponsorplatz.organisation.OrganisationView;
import ch.sponsorplatz.shared.exception.NotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.UUID;

@Controller
@RequestMapping("/organisationen/{orgSlug}/engagements/{engagementId}/beteiligungen")
public class EngagementBeteiligungController {

    private final EngagementBeteiligungService beteiligungen;
    private final OrganisationService organisationen;
    private final AccessControl zugriff;

    public EngagementBeteiligungController(
            EngagementBeteiligungService beteiligungen,
            OrganisationService organisationen,
            AccessControl zugriff) {
        this.beteiligungen = beteiligungen;
        this.organisationen = organisationen;
        this.zugriff = zugriff;
    }

    @PostMapping
    public String ladeEin(
            @PathVariable String orgSlug,
            @PathVariable UUID engagementId,
            @ModelAttribute EngagementBeteiligungForm form,
            Authentication auth,
            RedirectAttributes redirect) {
        OrganisationView verein = findeBerechtigteOrganisation(orgSlug, auth);
        beteiligungen.ladeEin(engagementId, verein.id(), auth.getName(), form.zuEingabe());
        redirect.addFlashAttribute("erfolgSchluessel", "engagement.beteiligung.eingeladen");
        return weiterleiten(verein.slug(), engagementId);
    }

    @PostMapping("/{beteiligungId}/zusagen")
    public String zusagen(
            @PathVariable String orgSlug,
            @PathVariable UUID engagementId,
            @PathVariable UUID beteiligungId,
            Authentication auth,
            RedirectAttributes redirect) {
        OrganisationView sponsor = findeBerechtigteOrganisation(orgSlug, auth);
        beteiligungen.zusagen(engagementId, beteiligungId, sponsor.id(), auth.getName());
        redirect.addFlashAttribute("erfolgSchluessel", "engagement.beteiligung.zugesagt");
        return weiterleiten(sponsor.slug(), engagementId);
    }

    @PostMapping("/{beteiligungId}/ablehnen")
    public String ablehnen(
            @PathVariable String orgSlug,
            @PathVariable UUID engagementId,
            @PathVariable UUID beteiligungId,
            Authentication auth,
            RedirectAttributes redirect) {
        OrganisationView sponsor = findeBerechtigteOrganisation(orgSlug, auth);
        beteiligungen.ablehnen(engagementId, beteiligungId, sponsor.id(), auth.getName());
        redirect.addFlashAttribute("erfolgSchluessel", "engagement.beteiligung.abgelehnt");
        return weiterleiten(sponsor.slug(), engagementId);
    }

    private OrganisationView findeBerechtigteOrganisation(String slug, Authentication auth) {
        OrganisationView organisation = organisationen.findeViewNachSlug(slug)
                .orElseThrow(() -> new NotFoundException("Organisation nicht gefunden."));
        if (!zugriff.kannSponsorDatenSehen(organisation.id(), auth)) {
            throw new NotFoundException("Organisation nicht gefunden.");
        }
        return organisation;
    }

    private static String weiterleiten(String slug, UUID engagementId) {
        return "redirect:/organisationen/" + slug + "/engagements/" + engagementId;
    }
}
