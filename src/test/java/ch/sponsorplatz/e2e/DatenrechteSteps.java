package ch.sponsorplatz.e2e;

import ch.sponsorplatz.anfrage.Nachricht;
import ch.sponsorplatz.anfrage.NachrichtRepository;
import ch.sponsorplatz.anfrage.SponsoringAnfrage;
import ch.sponsorplatz.anfrage.SponsoringAnfrageRepository;
import ch.sponsorplatz.anfrage.SponsoringAnfrageService;
import ch.sponsorplatz.audit.AuditLog;
import ch.sponsorplatz.audit.AuditLogRepository;
import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.KontoLoeschungService;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.OrganisationsLoeschauftragService;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.organisation.SponsorBranche;
import ch.sponsorplatz.projekt.Projekt;
import ch.sponsorplatz.projekt.ProjektRepository;
import ch.sponsorplatz.projekt.Sichtbarkeit;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.projekt.SponsoringPaketRepository;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageEingabe;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageService;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class DatenrechteSteps {

    private static final String PASSWORT = "Beispiel123!";

    @Autowired private E2EContext ctx;
    @Autowired private AppUserRepository benutzer;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private MitgliedschaftService mitgliedschaften;
    @Autowired private ProjektRepository projekte;
    @Autowired private SponsoringPaketRepository pakete;
    @Autowired private SponsoringAnfrageRepository anfragen;
    @Autowired private NachrichtRepository nachrichten;
    @Autowired private AuditLogRepository auditLogs;
    @Autowired private KontoLoeschungService kontoLoeschung;
    @Autowired private OrganisationsLoeschauftragService organisationsLoeschung;
    @Autowired private SponsoringAnfrageService anfrageService;
    @Autowired private PilotAnfrageService pilotAnfragen;
    @Autowired private PasswordEncoder passwortEncoder;
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbc;

    @Angenommen("ein Konto mit Anfrage, Nachricht und Einwilligung besteht")
    public void kontoMitAnfrageNachrichtUndEinwilligungBesteht() {
        AppUser user = neuerBenutzer();
        Organisation verein = neueOrganisation("beispielverein-export", OrgTyp.VEREIN);
        Organisation sponsor = organisationen.findBySlug("muster-versicherung").orElseThrow();
        mitgliedschaften.fuegeHinzu(verein.getId(), user.getId(), Rolle.ORG_OWNER, null);
        SponsoringAnfrage anfrage = neueAnfrage(user, verein, sponsor);
        neueNachricht(user, anfrage, "Beispielnachricht zum Export");
        pilotAnfragen.speichere(new PilotAnfrageEingabe(
                PilotAnfrageRolle.VEREIN, "Beispielverein Einwilligung", null, null,
                "8000", "Beispielort", "Beispiel", "Person", user.getEmail(),
                null, null, null, null, null, null, null, null, null, null, null, false),
                "198.51.100.41");
        ctx.getDaten().put("datenrechteUserId", user.getId());
        ctx.getDaten().put("datenrechteEmail", user.getEmail());
        ctx.getDaten().put("datenrechteAnfrageId", anfrage.getId());
    }

    @Wenn("die Person ihren Datenexport herunterlädt")
    public void personLaedtDatenexportHerunter() throws Exception {
        String email = ctx.daten("datenrechteEmail");
        var antwort = mockMvc.perform(get("/einstellungen/datenexport")
                        .with(user(email)))
                .andExpect(status().isOk())
                .andReturn();
        ctx.getDaten().put("datenrechteExport",
                objectMapper.readTree(antwort.getResponse().getContentAsString()));
    }

    @Dann("enthält der Export die gespeicherten Personendaten ohne Geheimnisse oder Kontakte")
    public void exportEnthaeltPersonendatenOhneGeheimnisseOderKontakte() {
        JsonNode export = ctx.daten("datenrechteExport");
        assertThat(export.path("benutzer").path("email").asText()).isEqualTo(ctx.daten("datenrechteEmail"));
        assertThat(export.path("anfragen")).hasSize(1);
        assertThat(export.path("nachrichten").get(0).path("text").asText())
                .isEqualTo("Beispielnachricht zum Export");
        assertThat(export.path("einwilligungen").get(0).path("wortlaut").asText()).isNotBlank();
        assertThat(export.toString()).doesNotContain("passwortHash", "lead");
    }

    @Angenommen("ein Konto mit Anfrage, Nachricht und Protokolleintrag besteht")
    public void kontoMitAnfrageNachrichtUndProtokollBesteht() {
        AppUser user = neuerBenutzer();
        Organisation verein = neueOrganisation("beispielverein-loeschung", OrgTyp.VEREIN);
        Organisation sponsor = organisationen.findBySlug("muster-versicherung").orElseThrow();
        SponsoringAnfrage anfrage = neueAnfrage(user, verein, sponsor);
        neueNachricht(user, anfrage, user.getAnzeigename() + " " + user.getEmail());

        AuditLog log = new AuditLog();
        log.setZeitpunkt(Instant.now());
        log.setAktion("BEISPIEL");
        log.setBereich("BENUTZER");
        log.setBenutzerId(user.getId());
        log.setBenutzerEmail(user.getEmail());
        log.setZielId(user.getId());
        log.setZielTyp("BENUTZER");
        log.setDetails(user.getAnzeigename() + " " + user.getEmail());
        log.setUmgebung("e2e");
        log = auditLogs.saveAndFlush(log);
        ctx.getDaten().put("datenrechteUserId", user.getId());
        ctx.getDaten().put("datenrechteEmail", user.getEmail());
        ctx.getDaten().put("datenrechteAnfrageId", anfrage.getId());
        ctx.getDaten().put("datenrechteName", user.getAnzeigename());
        ctx.getDaten().put("datenrechteAuditId", log.getId());
    }

    @Wenn("die Person ihr Konto mit Passwort und Bestätigung löscht")
    public void personLoeschtKontoMitBestaetigung() throws Exception {
        String email = ctx.daten("datenrechteEmail");
        mockMvc.perform(post("/einstellungen/konto-loeschen")
                        .with(user(email))
                        .with(csrf())
                        .param("passwort", PASSWORT)
                        .param("bestaetigung", "true"))
                .andExpect(status().is3xxRedirection());
    }

    @Dann("ist der Zugang beendet und Anfrage, Nachricht und Protokoll zeigen einen Platzhalter")
    public void kontoUndAbhaengigeDatenSindPseudonymisiert() throws Exception {
        UUID userId = ctx.daten("datenrechteUserId");
        String email = ctx.daten("datenrechteEmail");
        String name = ctx.daten("datenrechteName");
        AppUser geloescht = benutzer.findById(userId).orElseThrow();
        assertThat(geloescht.isAktiv()).isFalse();
        assertThat(geloescht.getEmail()).isNotEqualTo(email);
        assertThat(geloescht.getAnzeigename()).isEqualTo("Gelöschte Person");
        assertThat(geloescht.getPasswortHash()).doesNotContain(PASSWORT);
        SponsoringAnfrage anfrage = anfragen.findById(ctx.daten("datenrechteAnfrageId")).orElseThrow();
        assertThat(anfrage.getKontaktName()).isEqualTo("Gelöschte Person");
        assertThat(anfrage.getKontaktEmail()).isNull();
        assertThat(jdbc.queryForObject("""
                select count(*) from nachricht n
                  join app_user u on u.id = n.absender_id
                 where n.anfrage_id = ? and u.anzeigename = ?
                """, Integer.class, anfrage.getId(), "Gelöschte Person")).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select text from nachricht where anfrage_id = ?", String.class, anfrage.getId()))
                .doesNotContain(name, email);
        AuditLog log = auditLogs.findById(ctx.daten("datenrechteAuditId")).orElseThrow();
        assertThat(log.getBenutzerId()).isNull();
        assertThat(log.getBenutzerEmail()).isEqualTo("Gelöschte Person");
        assertThat(log.getDetails()).doesNotContain(name, email);
        mockMvc.perform(post("/login").with(csrf())
                        .param("username", email)
                        .param("password", PASSWORT))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.containsString("error")));
    }

    @Angenommen("eine Person ist letzte Eigentümerin ihrer Organisation")
    public void letzteEigentuemerinBesteht() {
        AppUser user = neuerBenutzer();
        Organisation verein = neueOrganisation("beispielverein-letzte-eigentuemerin", OrgTyp.VEREIN);
        mitgliedschaften.fuegeHinzu(verein.getId(), user.getId(), Rolle.ORG_OWNER, null);
        ctx.getDaten().put("datenrechteUserId", user.getId());
    }

    @Wenn("sie ihr Konto löschen will")
    public void letzteEigentuemerinLoeschtKonto() {
        AppUser user = benutzer.findById(ctx.daten("datenrechteUserId")).orElseThrow();
        assertThatThrownBy(() -> kontoLoeschung.loescheKonto(user.getId(), PASSWORT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Eigentümerschaft")
                .hasMessageContaining("Löschung der Organisation");
    }

    @Dann("wird die Löschung mit dem nötigen nächsten Schritt abgelehnt")
    public void letzteEigentuemerinBleibtAktiv() {
        assertThat(benutzer.findById(ctx.daten("datenrechteUserId")).orElseThrow().isAktiv()).isTrue();
    }

    @Angenommen("eine Eigentümerin verlangt die Löschung ihrer Organisation mit laufendem Engagement")
    public void eigentuemerinVerlangtLoeschungMitEngagement() {
        AppUser owner = neuerBenutzer();
        Organisation verein = neueOrganisation("beispielverein-organisationsloeschung", OrgTyp.VEREIN);
        Organisation sponsor = organisationen.findBySlug("muster-versicherung").orElseThrow();
        mitgliedschaften.fuegeHinzu(verein.getId(), owner.getId(), Rolle.ORG_OWNER, null);
        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName("Beispielprojekt Organisationslöschung");
        projekt.setSlug("beispielprojekt-loeschung-" + UUID.randomUUID());
        projekt.setSichtbarkeit(Sichtbarkeit.ENTWURF);
        projekt = projekte.saveAndFlush(projekt);
        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName("Beispielpaket Organisationslöschung");
        paket.setPreisChf(new BigDecimal("100.00"));
        paket = pakete.saveAndFlush(paket);
        SponsoringAnfrage anfrage = new SponsoringAnfrage();
        anfrage.setPaket(paket);
        anfrage.setAnfragenderOrg(sponsor);
        anfrage.setEmpfaengerOrg(verein);
        anfrage.setErstelltVon(owner);
        anfrage.setBetreff("Beispielanfrage");
        anfrage.setNachricht("Beispielanfrage zur Partnerschaft");
        anfrage.setKontaktName(owner.getAnzeigename());
        anfrage.setKontaktEmail(owner.getEmail());
        anfrage = anfragen.saveAndFlush(anfrage);
        anfrageService.annehme(anfrage.getId(), "Beispielzusage");

        var vorschau = organisationsLoeschung.vorschau(verein.getSlug(), owner.getId());
        assertThat(vorschau.engagements()).isNotEmpty();
        organisationsLoeschung.fordereAn(verein.getSlug(), owner.getId());
        UUID auftragId = organisationsLoeschung.offeneAuftraege().stream()
                .filter(auftrag -> auftrag.organisationId().equals(verein.getId()))
                .findFirst().orElseThrow().id();
        ctx.getDaten().put("datenrechteOrgId", verein.getId());
        ctx.getDaten().put("datenrechteOrgSlug", verein.getSlug());
        ctx.getDaten().put("datenrechteAuftragId", auftragId);
        ctx.getDaten().put("datenrechteOwnerEmail", owner.getEmail());
        ctx.getDaten().put("datenrechteAnfrageId", anfrage.getId());
        ctx.getDaten().put("datenrechteSponsorId", sponsor.getId());
    }

    @Wenn("die Verwaltung den Löschauftrag ausführt")
    public void verwaltungFuehrtLoeschauftragAus() throws Exception {
        UUID auftragId = ctx.daten("datenrechteAuftragId");
        String ownerEmail = ctx.daten("datenrechteOwnerEmail");
        AppUser admin = neuerBenutzer();
        admin.setPlatformRolle(PlatformRolle.PLATFORM_ADMIN);
        admin = benutzer.saveAndFlush(admin);
        mockMvc.perform(post("/admin/organisations-loeschungen/{id}/ausfuehren", auftragId)
                        .with(user(ownerEmail))
                        .with(csrf()))
                .andExpect(status().isForbidden());
        var antwort = mockMvc.perform(post("/admin/organisations-loeschungen/{id}/ausfuehren", auftragId)
                        .with(user(admin.getEmail()).roles("PLATFORM_ADMIN"))
                        .with(csrf()))
                .andReturn().getResponse();
        assertThat(antwort.getStatus()).as(antwort.getContentAsString()).isBetween(300, 399);
    }

    @Dann("bleiben Engagement und Gegenseite erhalten und die Organisationsdaten sind pseudonymisiert")
    public void organisationUndEngagementSindPseudonymisiert() {
        UUID orgId = ctx.daten("datenrechteOrgId");
        UUID anfrageId = ctx.daten("datenrechteAnfrageId");
        UUID sponsorId = ctx.daten("datenrechteSponsorId");
        UUID auftragId = ctx.daten("datenrechteAuftragId");
        assertThat(organisationen.findById(orgId).orElseThrow().getName())
                .isEqualTo("Gelöschte Organisation");
        assertThat(jdbc.queryForObject(
                "select count(*) from engagement where verein_org_id = ? and sponsor_org_id = ?",
                Integer.class, orgId, sponsorId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select count(*) from sponsoring_anfrage where id = ? and kontakt_email is null",
                Integer.class, anfrageId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select status from organisations_loeschauftrag where id = ?",
                String.class, auftragId)).isEqualTo("AUSGEFUEHRT");
    }

    private AppUser neuerBenutzer() {
        String email = ctx.eindeutigeEmail("datenrechte");
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setAnzeigename("Beispiel Person");
        user.setPasswortHash(passwortEncoder.encode(PASSWORT));
        user.setEmailVerifiziert(true);
        user.setAktiv(true);
        user.setOnboardingGesehen(true);
        return benutzer.saveAndFlush(user);
    }

    private Organisation neueOrganisation(String praefix, OrgTyp typ) {
        Organisation organisation = new Organisation();
        organisation.setName("Beispiel " + praefix);
        organisation.setSlug(praefix + "-" + UUID.randomUUID());
        organisation.setTyp(typ);
        organisation.setStatus(OrgStatus.VERIFIED);
        organisation.setBeispiel(true);
        if (typ == OrgTyp.VEREIN) {
            organisation.setBranche(Branche.SPORT);
        } else {
            organisation.setSponsorBranche(SponsorBranche.ANDERE);
        }
        return organisationen.saveAndFlush(organisation);
    }

    private SponsoringAnfrage neueAnfrage(AppUser user, Organisation verein, Organisation sponsor) {
        SponsoringAnfrage anfrage = new SponsoringAnfrage();
        anfrage.setAnfragenderOrg(verein);
        anfrage.setEmpfaengerOrg(sponsor);
        anfrage.setErstelltVon(user);
        anfrage.setBetreff("Beispielanfrage");
        anfrage.setNachricht("Beispielnachricht " + user.getAnzeigename() + " " + user.getEmail());
        anfrage.setKontaktName(user.getAnzeigename());
        anfrage.setKontaktEmail(user.getEmail());
        return anfragen.saveAndFlush(anfrage);
    }

    private void neueNachricht(AppUser user, SponsoringAnfrage anfrage, String text) {
        Nachricht nachricht = new Nachricht();
        nachricht.setAnfrage(anfrage);
        nachricht.setAbsender(user);
        nachricht.setText(text);
        nachrichten.saveAndFlush(nachricht);
    }
}
