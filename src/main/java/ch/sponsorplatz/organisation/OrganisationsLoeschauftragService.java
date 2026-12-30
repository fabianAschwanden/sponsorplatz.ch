package ch.sponsorplatz.organisation;

import ch.sponsorplatz.shared.exception.NotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class OrganisationsLoeschauftragService {

    private static final String ORGANISATION_PLATZHALTER = "Gelöschte Organisation";
    private static final String INHALT_PLATZHALTER = "Inhalt bei Löschung der Organisation entfernt.";

    private final OrganisationsLoeschauftragRepository auftraege;
    private final OrganisationRepository organisationen;
    private final MitgliedschaftRepository mitgliedschaften;
    private final OrganisationEngagementPort engagements;
    private final OrganisationAnlassbilderLoeschungPort anlassbilder;
    private final OrganisationLoeschungProtokollPort protokollPort;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public OrganisationsLoeschauftragService(
            OrganisationsLoeschauftragRepository auftraege,
            OrganisationRepository organisationen,
            MitgliedschaftRepository mitgliedschaften,
            OrganisationEngagementPort engagements,
            OrganisationAnlassbilderLoeschungPort anlassbilder,
            OrganisationLoeschungProtokollPort protokollPort,
            JdbcTemplate jdbc,
            Clock clock) {
        this.auftraege = auftraege;
        this.organisationen = organisationen;
        this.mitgliedschaften = mitgliedschaften;
        this.engagements = engagements;
        this.anlassbilder = anlassbilder;
        this.protokollPort = protokollPort;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public OrganisationsLoeschauftragView vorschau(String slug, UUID userId) {
        Organisation organisation = findeNachSlug(slug);
        pruefeEigentum(organisation.getId(), userId);
        return view(null, organisation);
    }

    public void fordereAn(String slug, UUID userId) {
        Organisation organisation = findeNachSlug(slug);
        pruefeEigentum(organisation.getId(), userId);
        if (auftraege.existsByOrganisationIdAndStatus(
                organisation.getId(), OrganisationsLoeschauftragStatus.OFFEN)) {
            throw new OrganisationsLoeschauftragBereitsOffenException();
        }
        auftraege.save(new OrganisationsLoeschauftrag(organisation.getId(), Instant.now(clock)));
    }

    @Transactional(readOnly = true)
    public boolean istEigentuemer(String slug, UUID userId) {
        Organisation organisation = findeNachSlug(slug);
        return mitgliedschaften.existsByUserIdAndOrgIdAndRolle(
                userId, organisation.getId(), Rolle.ORG_OWNER);
    }

    @Transactional(readOnly = true)
    public List<OrganisationsLoeschauftragView> offeneAuftraege() {
        return auftraege.findByStatusOrderByAngefordertAmAsc(OrganisationsLoeschauftragStatus.OFFEN).stream()
                .map(auftrag -> view(auftrag, findeNachId(auftrag.getOrganisationId())))
                .toList();
    }

    public void fuehreAus(UUID auftragId) {
        OrganisationsLoeschauftrag auftrag = auftraege.findeNachIdFuerUpdate(auftragId)
                .orElseThrow(() -> new NotFoundException("Löschauftrag nicht gefunden."));
        if (auftrag.getStatus() != OrganisationsLoeschauftragStatus.OFFEN) {
            throw new OrganisationsLoeschauftragBereitsBearbeitetException();
        }
        Organisation organisation = organisationen.findeNachIdFuerUpdate(auftrag.getOrganisationId())
                .orElseThrow(() -> new NotFoundException("Organisation nicht gefunden."));

        loescheKontakte(organisation.getId());
        loescheMitgliedschaften(organisation.getId());
        anonymisiereAnfragen(organisation.getId());
        anlassbilder.loescheAnlassbilder(organisation.getId());
        anonymisiereProjekte(organisation.getId());
        protokollPort.pseudonymisiere(organisation.getId(), organisation.getName());
        anonymisiereOrganisation(organisation);

        Instant jetzt = Instant.now(clock);
        auftrag.alsAusgefuehrtMarkieren(jetzt);
    }

    private Organisation findeNachSlug(String slug) {
        return organisationen.findBySlug(slug)
                .orElseThrow(() -> new NotFoundException("Organisation nicht gefunden."));
    }

    private Organisation findeNachId(UUID organisationId) {
        return organisationen.findById(organisationId)
                .orElseThrow(() -> new NotFoundException("Organisation nicht gefunden."));
    }

    private void pruefeEigentum(UUID organisationId, UUID userId) {
        if (!mitgliedschaften.existsByUserIdAndOrgIdAndRolle(userId, organisationId, Rolle.ORG_OWNER)) {
            throw new AccessDeniedException("Nur eine Eigentümerin kann die Löschung verlangen.");
        }
    }

    private OrganisationsLoeschauftragView view(
            OrganisationsLoeschauftrag auftrag, Organisation organisation) {
        return new OrganisationsLoeschauftragView(
                auftrag == null ? null : auftrag.getId(),
                organisation.getId(),
                organisation.getName(),
                organisation.getSlug(),
                auftrag == null ? null : auftrag.getAngefordertAm(),
                engagements.findeFuerLoeschvorschau(organisation.getId()));
    }

    private void loescheKontakte(UUID organisationId) {
        List<UUID> einwilligungen = jdbc.query(
                "select einwilligung_id from lead where besitzende_organisation_id = ?",
                (rs, row) -> rs.getObject(1, UUID.class), organisationId);
        jdbc.update("delete from lead where besitzende_organisation_id = ?", organisationId);
        for (UUID einwilligungId : einwilligungen) {
            jdbc.update("delete from einwilligung where id = ?", einwilligungId);
        }
        jdbc.update("delete from einladung where org_id = ?", organisationId);
        jdbc.update("delete from pilot_einladung where sponsor_organisation_id = ?", organisationId);
    }

    private void loescheMitgliedschaften(UUID organisationId) {
        mitgliedschaften.deleteAll(mitgliedschaften.findByOrgId(organisationId));
    }

    private void anonymisiereAnfragen(UUID organisationId) {
        List<UUID> anfrageIds = jdbc.query(
                "select id from sponsoring_anfrage where anfragender_org_id = ? or empfaenger_org_id = ?",
                (rs, row) -> rs.getObject(1, UUID.class), organisationId, organisationId);
        for (UUID anfrageId : anfrageIds) {
            jdbc.update("""
                    update sponsoring_anfrage
                       set kontakt_name = ?, kontakt_email = null, nachricht = ?, antwort = ?
                     where id = ?
                    """, ORGANISATION_PLATZHALTER, INHALT_PLATZHALTER, INHALT_PLATZHALTER, anfrageId);
            jdbc.update("update nachricht set text = ? where anfrage_id = ?", INHALT_PLATZHALTER, anfrageId);
        }
    }

    private void anonymisiereProjekte(UUID organisationId) {
        jdbc.update("""
                update sponsoring_paket
                   set name = ?, beschreibung = null, preis_chf = null, gegenleistungen = null, aktiv = false
                 where projekt_id in (select id from projekt where org_id = ?)
                """, "Gelöschtes Paket", organisationId);
        jdbc.update("""
                update projekt
                   set name = ?, slug = concat('geloescht-', id), beschreibung = null,
                       sichtbarkeit = 'ARCHIVIERT', kategorie = null, ort = null, veroeffentlicht_am = null
                 where org_id = ?
                """, "Gelöschtes Projekt", organisationId);
    }

    private void anonymisiereOrganisation(Organisation organisation) {
        organisation.setName(ORGANISATION_PLATZHALTER);
        organisation.setSlug("geloescht-" + organisation.getId().toString().replace("-", ""));
        organisation.setRechtsform(null);
        organisation.setSportart(null);
        organisation.setMitgliederzahl(null);
        organisation.setBeschreibung(null);
        organisation.setWebsiteUrl(null);
        organisation.setStatus(OrgStatus.SUSPENDED);
        organisation.setVerifiziertAm(null);
        organisation.setZefixUid(null);
        organisation.setIban(null);
        organisation.setStrasse(null);
        organisation.setPostleitzahl(null);
        organisation.setOrt(null);
        organisation.setBeispiel(true);
        organisation.setUebergeordneteOrg(null);
        organisationen.save(organisation);
    }
}
