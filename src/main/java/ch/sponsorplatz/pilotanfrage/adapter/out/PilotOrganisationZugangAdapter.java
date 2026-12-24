package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.einladung.EinladungsService;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationFormDto;
import ch.sponsorplatz.organisation.OrganisationService;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.organisation.SponsorBranche;
import ch.sponsorplatz.pilotanfrage.application.PilotOrganisationZugangPort;
import ch.sponsorplatz.pilotanfrage.application.PilotSponsorProfilPort;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageBereich;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Component
public class PilotOrganisationZugangAdapter implements PilotOrganisationZugangPort {

    private final OrganisationService organisationService;
    private final EinladungsService einladungsService;
    private final PilotSponsorProfilPort sponsorProfil;

    public PilotOrganisationZugangAdapter(
            OrganisationService organisationService, EinladungsService einladungsService,
            PilotSponsorProfilPort sponsorProfil) {
        this.organisationService = organisationService;
        this.einladungsService = einladungsService;
        this.sponsorProfil = sponsorProfil;
    }

    @Override
    @Transactional
    public UUID erstelleOrganisationUndLadeEin(PilotAnfrage anfrage, UUID benutzerId, Instant zeitpunkt) {
        if (anfrage.rolle() == PilotAnfrageRolle.SPONSOR
                && anfrage.sponsorArt() == ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt.MARKE) {
            Optional<UUID> bestehendeMarke = sponsorProfil.findeMarkeMitPilotZugang(anfrage.organisationsName());
            if (bestehendeMarke.isPresent()) {
                einladungsService.erstelleEinladung(
                        bestehendeMarke.get(), anfrage.email(), Rolle.ORG_OWNER, benutzerId);
                return bestehendeMarke.get();
            }
        }
        OrganisationFormDto formular = new OrganisationFormDto();
        formular.setTyp(anfrage.rolle() == PilotAnfrageRolle.VEREIN
                ? OrgTyp.VEREIN : OrgTyp.UNTERNEHMEN);
        formular.setName(anfrage.organisationsName());
        formular.setPostleitzahl(anfrage.plz());
        formular.setOrt(anfrage.ort());
        formular.setBranche(branche(anfrage.bereich()));
        formular.setSponsorBranche(anfrage.rolle() == PilotAnfrageRolle.SPONSOR
                ? SponsorBranche.ANDERE : null);

        Organisation organisation = organisationService.erstelleFuerPilotzugang(
                formular, anfrage.uid(), zeitpunkt);
        if (anfrage.rolle() == PilotAnfrageRolle.SPONSOR) {
            sponsorProfil.erfasseArt(organisation.getId(), anfrage.sponsorArt());
        }
        einladungsService.erstelleEinladung(
                organisation.getId(), anfrage.email(), Rolle.ORG_OWNER, benutzerId);
        return organisation.getId();
    }

    @Override
    @Transactional
    public void erneuereEinladung(UUID organisationId, String email, UUID benutzerId) {
        einladungsService.sendeErneut(organisationId, email, benutzerId);
    }

    private Branche branche(PilotAnfrageBereich bereich) {
        if (bereich == null) {
            return Branche.SPORT;
        }
        return switch (bereich) {
            case FITNESS_BEWEGUNG -> Branche.BEWEGUNG;
            case GESUNDHEIT_PRAEVENTION -> Branche.PRAEVENTION;
            default -> Branche.SPORT;
        };
    }
}
