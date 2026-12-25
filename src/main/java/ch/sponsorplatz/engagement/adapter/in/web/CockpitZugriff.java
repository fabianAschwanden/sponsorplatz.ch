package ch.sponsorplatz.engagement.adapter.in.web;

import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.organisation.AccessControl;
import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import ch.sponsorplatz.organisation.Rolle;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class CockpitZugriff {

    private static final Set<String> ROLLEN = Set.of(
            Rolle.ORG_OWNER.name(), Rolle.ORG_EDITOR.name(), Rolle.ORG_VIEWER.name());
    private static final String PLATTFORM_ADMIN = "ROLE_PLATFORM_ADMIN";

    private final AccessControl accessControl;
    private final AppUserRepository benutzer;
    private final MitgliedschaftRepository mitgliedschaften;

    public CockpitZugriff(
            AccessControl accessControl,
            AppUserRepository benutzer,
            MitgliedschaftRepository mitgliedschaften) {
        this.accessControl = accessControl;
        this.benutzer = benutzer;
        this.mitgliedschaften = mitgliedschaften;
    }

    public boolean darfSehen(UUID sponsorId, Authentication authentication) {
        if (!accessControl.kannSponsorDatenSehen(sponsorId, authentication)) {
            return false;
        }
        if (!istPlattformAdmin(authentication)) {
            return true;
        }
        return benutzer.findByEmail(authentication.getName())
                .map(user -> mitgliedschaften.zaehleMitgliedschaftenInHierarchie(
                        user.getId(), sponsorId, ROLLEN) > 0)
                .orElse(false);
    }

    private boolean istPlattformAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(PLATTFORM_ADMIN::equals);
    }
}
