package ch.sponsorplatz.engagement.adapter.in.web;

import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(basePackages = "ch.sponsorplatz")
public class CockpitZugangAdvice {

    private final ObjectProvider<MitgliedschaftRepository> mitgliedschaftRepositoryProvider;

    public CockpitZugangAdvice(ObjectProvider<MitgliedschaftRepository> mitgliedschaftRepositoryProvider) {
        this.mitgliedschaftRepositoryProvider = mitgliedschaftRepositoryProvider;
    }

    @ModelAttribute("cockpitSponsorSlug")
    public String cockpitSponsorSlug(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
            return null;
        }
        MitgliedschaftRepository repository = mitgliedschaftRepositoryProvider.getIfAvailable();
        if (repository == null) {
            return null;
        }
        return repository.findSponsorCockpitSlugs(authentication.getName())
                .stream()
                .findFirst()
                .orElse(null);
    }
}
