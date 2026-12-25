package ch.sponsorplatz.engagement.adapter.out;

import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungRechtPort;
import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import ch.sponsorplatz.organisation.Rolle;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Component
public class EngagementBeteiligungRechtAdapter implements EngagementBeteiligungRechtPort {

    private static final Set<String> BEARBEITUNGSROLLEN = Set.of(
            Rolle.ORG_OWNER.name(), Rolle.ORG_EDITOR.name());

    private final AppUserRepository benutzer;
    private final MitgliedschaftRepository mitgliedschaften;

    public EngagementBeteiligungRechtAdapter(
            AppUserRepository benutzer, MitgliedschaftRepository mitgliedschaften) {
        this.benutzer = benutzer;
        this.mitgliedschaften = mitgliedschaften;
    }

    @Override
    public boolean kannBearbeiten(String email, UUID organisationId) {
        if (email == null || email.isBlank() || organisationId == null) {
            return false;
        }
        return benutzer.findByEmail(email.toLowerCase(Locale.ROOT))
                .map(user -> user.getPlatformRolle() == PlatformRolle.PLATFORM_ADMIN
                        || mitgliedschaften.zaehleMitgliedschaftenInHierarchie(
                                user.getId(), organisationId, BEARBEITUNGSROLLEN) > 0)
                .orElse(false);
    }
}
