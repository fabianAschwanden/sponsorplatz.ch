package ch.sponsorplatz.sponsorart.adapter.out;

import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.OrganisationService;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.sponsorart.application.SponsorArtSpeicherPort;
import ch.sponsorplatz.sponsorart.application.SponsorOrganisationPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class OrganisationSponsorArtAdapter implements SponsorOrganisationPort {

    private final OrganisationService organisationService;
    private final OrganisationRepository organisationen;
    private final MitgliedschaftRepository mitgliedschaften;
    private final AppUserRepository benutzer;
    private final SponsorArtSpeicherPort sponsorProfile;

    public OrganisationSponsorArtAdapter(
            OrganisationService organisationService,
            OrganisationRepository organisationen,
            MitgliedschaftRepository mitgliedschaften,
            AppUserRepository benutzer,
            SponsorArtSpeicherPort sponsorProfile) {
        this.organisationService = organisationService;
        this.organisationen = organisationen;
        this.mitgliedschaften = mitgliedschaften;
        this.benutzer = benutzer;
        this.sponsorProfile = sponsorProfile;
    }

    @Override
    public Optional<OrganisationDaten> findeNachSlug(String slug) {
        return organisationService.findeNachSlug(slug).map(this::daten);
    }

    @Override
    public Optional<OrganisationDaten> findeNachId(UUID organisationId) {
        return organisationen.findById(organisationId).map(this::daten);
    }

    @Override
    public boolean istMarke(UUID organisationId) {
        return organisationen.findById(organisationId)
                .filter(org -> org.getTyp() == OrgTyp.UNTERNEHMEN)
                .filter(org -> org.getStatus() == OrgStatus.VERIFIED)
                .flatMap(org -> sponsorProfile.findeProfil(organisationId))
                .map(profil -> profil.art() != null
                        && profil.art().name().equals("MARKE"))
                .orElse(false);
    }

    @Override
    public boolean kannBearbeiten(UUID benutzerId, UUID organisationId) {
        if (benutzerId == null) {
            return false;
        }
        return mitgliedschaften.zaehleMitgliedschaftenInHierarchie(
                benutzerId, organisationId, List.of(Rolle.ORG_EDITOR.name(), Rolle.ORG_OWNER.name())) > 0;
    }

    @Override
    public boolean istPlattformAdmin(UUID benutzerId) {
        return benutzerId != null && benutzer.findById(benutzerId)
                .map(user -> user.getPlatformRolle() == PlatformRolle.PLATFORM_ADMIN)
                .orElse(false);
    }

    private OrganisationDaten daten(Organisation organisation) {
        return new OrganisationDaten(
                organisation.getId(), organisation.getSlug(), organisation.getName(),
                organisation.getTyp() == OrgTyp.UNTERNEHMEN);
    }
}
