package ch.sponsorplatz.organisation;

import ch.sponsorplatz.benutzer.application.KontoLoeschungBeitrag;
import ch.sponsorplatz.benutzer.application.KontoLoeschungLetzteEigentuemerschaftException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Component
public class OrganisationsKontoLoeschungAdapter implements KontoLoeschungBeitrag {

    private final MitgliedschaftRepository mitgliedschaften;

    public OrganisationsKontoLoeschungAdapter(MitgliedschaftRepository mitgliedschaften) {
        this.mitgliedschaften = mitgliedschaften;
    }

    @Override
    @Transactional(readOnly = true)
    public void pruefe(UUID userId) {
        var organisationen = mitgliedschaften.findByUserId(userId).stream()
                .filter(m -> m.getRolle() == Rolle.ORG_OWNER
                        && mitgliedschaften.countByOrgIdAndRolle(m.getOrg().getId(), Rolle.ORG_OWNER) == 1)
                .map(m -> new KontoLoeschungLetzteEigentuemerschaftException.OrganisationHinweis(
                        m.getOrg().getName(), m.getOrg().getSlug()))
                .toList();
        if (!organisationen.isEmpty()) {
            throw new KontoLoeschungLetzteEigentuemerschaftException(organisationen);
        }
    }

    @Override
    @Transactional
    public void pseudonymisiere(UUID userId, String email, String anzeigename) {
        mitgliedschaften.deleteAll(mitgliedschaften.findByUserId(userId));
    }
}
