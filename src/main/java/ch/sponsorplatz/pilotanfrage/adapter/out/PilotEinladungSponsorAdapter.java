package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.organisation.AccessControl;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.pilotanfrage.application.PilotEinladungSponsor;
import ch.sponsorplatz.pilotanfrage.application.PilotEinladungSponsorPort;
import ch.sponsorplatz.pilotanfrage.application.PilotEinladungZugriffVerweigertException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Component
public class PilotEinladungSponsorAdapter implements PilotEinladungSponsorPort {

    private final AccessControl accessControl;
    private final OrganisationRepository organisationen;

    public PilotEinladungSponsorAdapter(
            AccessControl accessControl, OrganisationRepository organisationen) {
        this.accessControl = accessControl;
        this.organisationen = organisationen;
    }

    @Override
    public PilotEinladungSponsor ladeGeprueftenMitEditrecht(UUID sponsorOrganisationId, String benutzerEmail) {
        if (sponsorOrganisationId == null || benutzerEmail == null || benutzerEmail.isBlank()) {
            throw new PilotEinladungZugriffVerweigertException();
        }
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                benutzerEmail.trim().toLowerCase(Locale.ROOT), null, List.of());
        if (!accessControl.kannOrgEditieren(sponsorOrganisationId, authentication)) {
            throw new PilotEinladungZugriffVerweigertException();
        }
        Organisation sponsor = organisationen.findById(sponsorOrganisationId)
                .orElseThrow(PilotEinladungZugriffVerweigertException::new);
        if (sponsor.getTyp() != OrgTyp.UNTERNEHMEN
                || sponsor.getStatus() == null
                || !sponsor.getStatus().istSichtbar()) {
            throw new PilotEinladungZugriffVerweigertException();
        }
        return new PilotEinladungSponsor(sponsor.getId(), sponsor.getName());
    }
}
