package ch.sponsorplatz.organisation;


import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Immutable View-DTO für Organisation — verhindert, dass Entities den Service-Layer verlassen.
 */
public record OrganisationView(
        UUID id,
        String name,
        String slug,
        OrgTyp typ,
        OrgStatus status,
        String rechtsform,
        Branche branche,
        SponsorBranche sponsorBranche,
        String beschreibung,
        String websiteUrl,
        Instant registriertAm,
        Instant verifiziertAm,
        UUID uebergeordneteOrgId,
        String uebergeordneteOrgName,
        String uebergeordneteOrgSlug,
        String logoUrl,
        boolean beispiel,
        VereinsSportart sportart,
        Integer mitgliederzahl,
        String postleitzahl,
        String ort
) {

    public OrganisationView(
            UUID id, String name, String slug, OrgTyp typ, OrgStatus status, String rechtsform,
            Branche branche, SponsorBranche sponsorBranche, String beschreibung, String websiteUrl,
            Instant registriertAm, Instant verifiziertAm, UUID uebergeordneteOrgId,
            String uebergeordneteOrgName, String uebergeordneteOrgSlug, String logoUrl,
            boolean beispiel) {
        this(id, name, slug, typ, status, rechtsform, branche, sponsorBranche, beschreibung, websiteUrl,
                registriertAm, verifiziertAm, uebergeordneteOrgId, uebergeordneteOrgName,
            uebergeordneteOrgSlug, logoUrl, beispiel, null, null, null, null);
    }

    public OrganisationView(
            UUID id, String name, String slug, OrgTyp typ, OrgStatus status, String rechtsform,
            Branche branche, SponsorBranche sponsorBranche, String beschreibung, String websiteUrl,
            Instant registriertAm, Instant verifiziertAm, UUID uebergeordneteOrgId,
            String uebergeordneteOrgName, String uebergeordneteOrgSlug, String logoUrl) {
        this(id, name, slug, typ, status, rechtsform, branche, sponsorBranche, beschreibung, websiteUrl,
            registriertAm, verifiziertAm, uebergeordneteOrgId, uebergeordneteOrgName,
            uebergeordneteOrgSlug, logoUrl, false, null, null, null, null);
    }

    public static OrganisationView von(Organisation org) {
        Organisation eltern = org.getUebergeordneteOrg();
        return new OrganisationView(
                org.getId(),
                org.getName(),
                org.getSlug(),
                org.getTyp(),
                org.getStatus(),
                org.getRechtsform(),
                org.getBranche(),
                org.getSponsorBranche(),
                org.getBeschreibung(),
                org.getWebsiteUrl(),
                org.getRegistriertAm(),
                org.getVerifiziertAm(),
                eltern != null ? eltern.getId() : null,
                eltern != null ? eltern.getName() : null,
                eltern != null ? eltern.getSlug() : null,
                null,
                org.isBeispiel(),
                org.getSportart(),
                org.getMitgliederzahl(),
                org.getPostleitzahl(),
                org.getOrt()
        );
    }

    public static List<OrganisationView> von(List<Organisation> orgs) {
        return orgs.stream().map(OrganisationView::von).toList();
    }

    /**
     * Kopie der View mit ergänztem {@code logoUrl} — für Detail-/Listen-Mapping
     * ohne Entity-Touch. Logo ist ein separates {@code MedienAsset} (AssetTyp.LOGO),
     * das der Controller nachreicht (analog {@code ProjektView.mitCoverUrl}).
     */
    public OrganisationView mitLogoUrl(String logoUrl) {
        return new OrganisationView(
                id, name, slug, typ, status, rechtsform, branche, sponsorBranche,
                beschreibung, websiteUrl, registriertAm, verifiziertAm,
                uebergeordneteOrgId, uebergeordneteOrgName, uebergeordneteOrgSlug,
                logoUrl, beispiel, sportart, mitgliederzahl, postleitzahl, ort);
    }

    /** Prüft ob diese Org eine Unterorganisation ist. */
    public boolean istUnterorganisation() {
        return uebergeordneteOrgId != null;
    }
}

