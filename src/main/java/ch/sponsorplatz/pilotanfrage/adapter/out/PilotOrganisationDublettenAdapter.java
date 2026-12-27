package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.pilotanfrage.application.PilotOrganisationDublettenPort;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class PilotOrganisationDublettenAdapter implements PilotOrganisationDublettenPort {

    private final OrganisationRepository organisationen;

    public PilotOrganisationDublettenAdapter(OrganisationRepository organisationen) {
        this.organisationen = organisationen;
    }

    @Override
    public Optional<String> findeBestehendenOrganisationsnamen(
            String name, String plz, PilotAnfrageRolle rolle) {
        if (name == null || name.isBlank() || plz == null || plz.isBlank() || rolle == null) {
            return Optional.empty();
        }
        OrgTyp typ = rolle == PilotAnfrageRolle.VEREIN ? OrgTyp.VEREIN : OrgTyp.UNTERNEHMEN;
        return organisationen.findFirstByNameIgnoreCaseAndPostleitzahlAndTypOrderByCreatedAtAsc(
                        name.strip(), plz.strip(), typ)
                .map(Organisation::getName);
    }
}
