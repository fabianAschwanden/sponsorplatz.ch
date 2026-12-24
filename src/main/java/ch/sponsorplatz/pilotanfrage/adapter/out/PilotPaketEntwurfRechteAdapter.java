package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.pilotanfrage.application.PilotPaketEntwurfRechtePort;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Component
public class PilotPaketEntwurfRechteAdapter implements PilotPaketEntwurfRechtePort {

    private static final Set<Rolle> LESERECHTE =
            Set.of(Rolle.ORG_OWNER, Rolle.ORG_EDITOR, Rolle.ORG_VIEWER);
    private static final Set<Rolle> BEARBEITUNGSRECHTE = Set.of(Rolle.ORG_OWNER, Rolle.ORG_EDITOR);

    private final AppUserRepository benutzer;
    private final MitgliedschaftRepository mitgliedschaften;

    public PilotPaketEntwurfRechteAdapter(
            AppUserRepository benutzer, MitgliedschaftRepository mitgliedschaften) {
        this.benutzer = benutzer;
        this.mitgliedschaften = mitgliedschaften;
    }

    @Override
    public boolean kannOrganisationSehen(String email, UUID organisationId) {
        return hatRecht(email, organisationId, LESERECHTE);
    }

    @Override
    public boolean kannOrganisationBearbeiten(String email, UUID organisationId) {
        return hatRecht(email, organisationId, BEARBEITUNGSRECHTE);
    }

    private boolean hatRecht(String email, UUID organisationId, Collection<Rolle> rollen) {
        if (email == null || organisationId == null) {
            return false;
        }
        return benutzer.findByEmail(email.toLowerCase(Locale.ROOT))
                .map(user -> user.getPlatformRolle() == PlatformRolle.PLATFORM_ADMIN
                        || mitgliedschaften.zaehleMitgliedschaftenInHierarchie(
                                user.getId(), organisationId,
                                rollen.stream().map(Enum::name).toList()) > 0)
                .orElse(false);
    }
}
