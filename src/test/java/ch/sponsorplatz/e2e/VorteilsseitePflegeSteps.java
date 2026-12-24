package ch.sponsorplatz.e2e;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteVorteilDaten;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteZugriffVerweigertException;
import ch.sponsorplatz.vorteilsseite.domain.VorteilArt;
import ch.sponsorplatz.vorteilsseite.domain.VorteilZielgruppe;
import io.cucumber.java.After;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class VorteilsseitePflegeSteps {

    @Autowired private AppUserRepository benutzer;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private MitgliedschaftService mitgliedschaften;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private VorteilsseiteService service;

    private UUID benutzerId;
    private UUID vereinId;
    private UUID partnerId;
    private UUID seiteId;
    private String vereinSlug;
    private String partnerSlug;
    private String kurzlink;
    private UUID ersterVorteilId;
    private UUID zweiterVorteilId;

    @Angenommen("eine verbundene Agentur und ein Verein für die Vorteilsseite bestehen")
    public void verbundeneOrganisationenBestehen() {
        AppUser partnerBenutzer = benutzer.findByEmail(E2EFixtures.SPONSOR_EMAIL).orElseThrow();
        benutzerId = partnerBenutzer.getId();
        Organisation partner = organisationen.findBySlug("muster-versicherung").orElseThrow();
        partnerId = partner.getId();
        partnerSlug = partner.getSlug();

        Organisation verein = new Organisation();
        verein.setName("Beispielverein Vorteilsseite");
        verein.setSlug("beispielverein-vorteilsseite-" + UUID.randomUUID());
        verein.setTyp(OrgTyp.VEREIN);
        verein.setBranche(Branche.SPORT);
        verein.setStatus(OrgStatus.VERIFIED);
        verein = organisationen.saveAndFlush(verein);
        vereinId = verein.getId();
        vereinSlug = verein.getSlug();
        mitgliedschaften.fuegeHinzu(vereinId, benutzerId, Rolle.ORG_OWNER, null);

        UUID anfrageId = UUID.randomUUID();
        jdbc.update("""
                insert into sponsoring_anfrage
                    (id, paket_id, anfragender_org_id, empfaenger_org_id, status)
                values (?, null, ?, ?, 'ANGENOMMEN')
                """, anfrageId, partnerId, vereinId);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        E2EFixtures.SPONSOR_EMAIL, "", List.of()));
    }

    @Wenn("die Partnerin einen Vorteil erfasst")
    public void partnerinErfasstVorteil() {
        legeSeiteAn();
        service.speichereVorteil(partnerSlug, kurzlink, null, vorteil("Erster Vorteil"), benutzerId);
    }

    @Dann("sieht der Verein den Baustein, kann ihn aber nicht pflegen")
    public void vereinKannNurAnsehen() {
        assertThat(service.pflege(vereinSlug, kurzlink).vorteile())
                .extracting(vorteil -> vorteil.titel())
                .containsExactly("Erster Vorteil");
        assertThatThrownBy(() -> service.speichereVorteil(
                vereinSlug, kurzlink, null, vorteil("Unberechtigter Vorteil"), benutzerId))
                .isInstanceOf(VorteilsseiteZugriffVerweigertException.class);
    }

    @Wenn("die Partnerin und der Verein die Seite freigeben")
    public void beideOrganisationenGebenFrei() {
        legeSeiteAn();
        assertThat(service.findeOeffentlicheSeite(kurzlink)).isEmpty();
        service.erteileFreigabe(partnerSlug, kurzlink, benutzerId);
        assertThat(service.findeOeffentlicheSeite(kurzlink)).isEmpty();
        service.erteileFreigabe(vereinSlug, kurzlink, benutzerId);
    }

    @Dann("ist die Vorteilsseite öffentlich und kann wieder offline genommen werden")
    public void seiteWirdErstNachBeidenFreigabenOeffentlich() {
        assertThat(service.findeOeffentlicheSeite(kurzlink)).isPresent();
        service.zieheFreigabeZurueck(vereinSlug, kurzlink, benutzerId);
        assertThat(service.findeOeffentlicheSeite(kurzlink)).isEmpty();
        service.zieheFreigabeZurueck(partnerSlug, kurzlink, benutzerId);
        List<String> aktionen = jdbc.queryForList(
                "select aktion from audit_log where ziel_id = ?", String.class, seiteId);
        assertThat(aktionen).contains(
                "VORTEILSSEITE_FREIGABE_PARTNER_ERTEILT",
                "VORTEILSSEITE_FREIGABE_VEREIN_ERTEILT",
                "VORTEILSSEITE_FREIGABE_VEREIN_ZURUECKGEZOGEN",
                "VORTEILSSEITE_FREIGABE_PARTNER_ZURUECKGEZOGEN");
        assertThat(jdbc.queryForObject(
                "select count(*) from audit_log where ziel_id = ? and benutzer_id = ?",
                Integer.class, seiteId, benutzerId)).isEqualTo(5);
    }

    @Wenn("die Partnerin Bausteine ändert, entfernt und verschiebt")
    public void partnerinAendertEntferntUndVerschiebtBausteine() {
        legeSeiteAn();
        ersterVorteilId = service.speichereVorteil(
                partnerSlug, kurzlink, null, vorteil("Erster Vorteil"), benutzerId);
        zweiterVorteilId = service.speichereVorteil(
                partnerSlug, kurzlink, null, vorteil("Zweiter Vorteil"), benutzerId);
        service.speichereVorteil(
                partnerSlug, kurzlink, ersterVorteilId, vorteil("Geänderter Vorteil"), benutzerId);
        service.verschiebeVorteil(partnerSlug, kurzlink, zweiterVorteilId, -1, benutzerId);
        service.entferneVorteil(partnerSlug, kurzlink, ersterVorteilId, benutzerId);
        seiteId = jdbc.queryForObject(
                "select id from vorteilsseite where kurzlink = ?", UUID.class, kurzlink);
    }

    @Dann("sind alle Bausteinänderungen im Protokoll festgehalten")
    public void alleAenderungenSindProtokolliert() {
        List<String> aktionen = jdbc.queryForList(
                "select aktion from audit_log where ziel_id = ? order by zeitpunkt, id",
                String.class, seiteId);
        assertThat(aktionen).contains(
                "VORTEIL_ANGELEGT", "VORTEIL_GEAENDERT", "VORTEIL_VERSCHOBEN", "VORTEIL_ENTFERNT");
        assertThat(jdbc.queryForObject(
                "select count(*) from audit_log where ziel_id = ? and benutzer_id = ?",
                Integer.class, seiteId, benutzerId)).isEqualTo(7);
        assertThat(jdbc.queryForObject(
                """
                select count(*) from audit_log
                 where ziel_id = ?
                   and aktion in ('VORTEIL_ANGELEGT', 'VORTEIL_GEAENDERT',
                                  'VORTEIL_VERSCHOBEN', 'VORTEIL_ENTFERNT')
                """,
                Integer.class, seiteId)).isEqualTo(6);
        List<String> details = jdbc.queryForList(
                """
                select details from audit_log
                 where ziel_id = ?
                   and aktion in ('VORTEIL_ANGELEGT', 'VORTEIL_GEAENDERT',
                                  'VORTEIL_VERSCHOBEN', 'VORTEIL_ENTFERNT')
                """,
                String.class, seiteId);
        assertThat(details).allSatisfy(text -> assertThat(text).contains("vorteil_id="));
        assertThat(details).anyMatch(text -> text.contains(ersterVorteilId.toString()));
        assertThat(details).anyMatch(text -> text.contains(zweiterVorteilId.toString()));
        assertThat(details).noneMatch(text -> text.contains("Geänderter Vorteil"));
    }

    @After
    public void clearSecurityContextAndAudit() {
        if (seiteId != null) {
            jdbc.update("delete from audit_log where ziel_id = ?", seiteId);
        }
        SecurityContextHolder.clearContext();
    }

    private void legeSeiteAn() {
        kurzlink = service.legeAn(partnerSlug, vereinId, benutzerId);
        seiteId = jdbc.queryForObject(
                "select id from vorteilsseite where kurzlink = ?", UUID.class, kurzlink);
    }

    private static VorteilsseiteVorteilDaten vorteil(String titel) {
        return new VorteilsseiteVorteilDaten(
                VorteilArt.AKTION, titel, "Konditionen nur als Text.",
                VorteilZielgruppe.ALLE, "Bei der Partnerin", "Anderswo", null);
    }
}
