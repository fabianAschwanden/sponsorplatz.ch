package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.pilotanfrage.application.PilotVereinsDublettenPort;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class PilotVereinsDublettenAdapter implements PilotVereinsDublettenPort {

    private final OrganisationRepository organisationen;

    public PilotVereinsDublettenAdapter(OrganisationRepository organisationen) {
        this.organisationen = organisationen;
    }

    @Override
    public Optional<String> findeBestehendenVereinsnamen(String name, String plz) {
        if (name == null || name.isBlank() || plz == null || plz.isBlank()) {
            return Optional.empty();
        }
        return organisationen.findFirstByNameIgnoreCaseAndPostleitzahlAndTypOrderByCreatedAtAsc(
                        name.strip(), plz.strip(), OrgTyp.VEREIN)
                .map(Organisation::getName);
    }
}
