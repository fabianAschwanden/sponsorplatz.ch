package ch.sponsorplatz.vorteilsseite.adapter.out;

import ch.sponsorplatz.organisation.AccessControl;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteRechtePort;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class VorteilsseiteRechteAdapter implements VorteilsseiteRechtePort {

    private final AccessControl accessControl;

    public VorteilsseiteRechteAdapter(AccessControl accessControl) {
        this.accessControl = accessControl;
    }

    @Override
    public boolean kannOrganisationBearbeiten(UUID organisationId) {
        return accessControl.kannOrgEditieren(
                organisationId, SecurityContextHolder.getContext().getAuthentication());
    }
}
