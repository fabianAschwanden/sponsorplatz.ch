package ch.sponsorplatz.vorteilsseite.adapter.out.persistenz;

import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteAblage;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteDaten;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteOrganisation;
import ch.sponsorplatz.vorteilsseite.domain.Vorteilsseite;
import ch.sponsorplatz.vorteilsseite.domain.Vorteil;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class VorteilsseiteJpaAdapter implements VorteilsseiteAblage {

    private final VorteilsseiteRepository vorteilsseiten;
    private final VorteilRepository vorteile;
    private final OrganisationRepository organisationen;

    public VorteilsseiteJpaAdapter(
            VorteilsseiteRepository vorteilsseiten,
            VorteilRepository vorteile,
            OrganisationRepository organisationen) {
        this.vorteilsseiten = vorteilsseiten;
        this.vorteile = vorteile;
        this.organisationen = organisationen;
    }

    @Override
    @Transactional
    public void speichere(Vorteilsseite seite) {
        vorteilsseiten.saveAndFlush(new VorteilsseiteEntity(seite));
        vorteile.deleteByVorteilsseiteId(seite.id());
        vorteile.saveAll(seite.vorteile().stream().map(VorteilEntity::new).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VorteilsseiteDaten> findeNachKurzlink(String kurzlink) {
        return vorteilsseiten.findByKurzlink(kurzlink).map(this::alsDaten);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VorteilsseiteOrganisation> findeOrganisationNachSlug(String slug) {
        return organisationen.findBySlug(slug).map(organisation -> new VorteilsseiteOrganisation(
                organisation.getId(), organisation.getSlug(), organisation.getName(),
                organisation.getTyp() == OrgTyp.VEREIN));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VorteilsseiteDaten> findeFuerOrganisation(java.util.UUID organisationId) {
        return vorteilsseiten.findByVereinIdOrPartnerIdOrderByKurzlink(organisationId, organisationId).stream()
                .map(this::alsDaten)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existiertFuerVerein(java.util.UUID vereinId) {
        return vorteilsseiten.existsByVereinId(vereinId);
    }

    private VorteilsseiteDaten alsDaten(VorteilsseiteEntity entity) {
        List<Vorteil> bausteine = vorteile.findByVorteilsseiteIdOrderByPositionAsc(entity.id())
                .stream()
                .map(VorteilEntity::alsDomain)
                .toList();
        Vorteilsseite seite = entity.alsDomain(bausteine);
        Organisation verein = organisationen.findById(seite.vereinId()).orElseThrow();
        Organisation partner = organisationen.findById(seite.partnerId()).orElseThrow();
        return new VorteilsseiteDaten(
                seite,
                verein.getName(), verein.getSlug(), verein.getStatus().istSichtbar(),
                partner.getName(), partner.getSlug(), partner.getStatus().istSichtbar(), verein.isBeispiel());
    }
}
