package ch.sponsorplatz.lead.adapter.out;

import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.lead.application.LeadOrganisationPort;
import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.Rolle;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Component
public class LeadOrganisationAdapter implements LeadOrganisationPort {

    private static final Set<Rolle> LESERECHTE =
            Set.of(Rolle.ORG_OWNER, Rolle.ORG_EDITOR, Rolle.ORG_VIEWER);
    private static final Set<Rolle> BEARBEITUNGSRECHTE = Set.of(Rolle.ORG_OWNER, Rolle.ORG_EDITOR);

    private final OrganisationRepository organisationen;
    private final AppUserRepository benutzer;
    private final MitgliedschaftRepository mitgliedschaften;

    public LeadOrganisationAdapter(
            OrganisationRepository organisationen,
            AppUserRepository benutzer,
            MitgliedschaftRepository mitgliedschaften) {
        this.organisationen = organisationen;
        this.benutzer = benutzer;
        this.mitgliedschaften = mitgliedschaften;
    }

    @Override
    public java.util.Optional<UUID> findeIdNachSlug(String slug) {
        return organisationen.findBySlug(slug).map(org -> org.getId());
    }

    @Override
    public boolean istDirektesMitglied(String email, UUID organisationId) {
        if (email == null || organisationId == null) {
            return false;
        }
        return benutzer.findByEmail(email.toLowerCase(Locale.ROOT))
                .map(user -> mitgliedschaften.existsByUserIdAndOrgIdAndRolleIn(
                        user.getId(), organisationId, LESERECHTE))
                .orElse(false);
    }

    @Override
    public boolean istMitgliedMitBearbeitungsrecht(String email, UUID organisationId) {
        if (email == null || organisationId == null) {
            return false;
        }
        return benutzer.findByEmail(email.toLowerCase(Locale.ROOT))
                .map(user -> mitgliedschaften.existsByUserIdAndOrgIdAndRolleIn(
                        user.getId(), organisationId, BEARBEITUNGSRECHTE))
                .orElse(false);
    }
}
