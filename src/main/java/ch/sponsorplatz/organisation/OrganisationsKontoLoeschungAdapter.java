package ch.sponsorplatz.organisation;

import ch.sponsorplatz.benutzer.KontoLoeschungBeitrag;
import ch.sponsorplatz.benutzer.KontoLoeschungRegel;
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
        boolean letzteEigentuemerschaft = mitgliedschaften.findByUserId(userId).stream()
                .anyMatch(m -> m.getRolle() == Rolle.ORG_OWNER
                        && mitgliedschaften.countByOrgIdAndRolle(m.getOrg().getId(), Rolle.ORG_OWNER) == 1);
        KontoLoeschungRegel.pruefeLetzteEigentuemerschaft(letzteEigentuemerschaft);
    }

    @Override
    @Transactional
    public void pseudonymisiere(UUID userId, String email, String anzeigename) {
        mitgliedschaften.deleteAll(mitgliedschaften.findByUserId(userId));
    }
}
