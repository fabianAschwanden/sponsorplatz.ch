package ch.sponsorplatz.e2e;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.einladung.EinladungRepository;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageVerwaltungService;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageZusageErgebnis;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageStatus;
import ch.sponsorplatz.projekt.ProjektService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;

import java.time.Instant;
import java.sql.Timestamp;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

public class PilotAnfrageZugangSteps {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private PilotAnfrageVerwaltungService verwaltung;
    @Autowired private EinladungRepository einladungRepository;
    @Autowired private E2EMailCaptureConfig.CapturingMailVersand mailVersand;
    @Autowired private MitgliedschaftService mitgliedschaftService;
    @Autowired private ProjektService projektService;
    @Autowired private MockMvc mockMvc;

    private UUID anfrageId;
    private UUID adminId;
    private String email;
    private String markenName;
    private String alterToken;
    private boolean zusageErfolgreich;

    @Angenommen("eine neue Pilot-Anfrage für eine freigeschaltete Region vorliegt")
    public void anfrageInFreigeschalteterRegion() {
        neueAnfrage();
    }

    @Angenommen("die Anfrage enthält ein Probepaket")
    public void anfrageEnthaeltProbepaket() {
        jdbc.update("update pilot_anfrage set paketname = ?, gegenleistungen = ? where id = ?",
                "Beispiel-Probepaket", "stand, trikot", anfrageId);
    }

    @Angenommen("eine neue Pilot-Anfrage für eine nicht freigeschaltete Region vorliegt")
    public void anfrageInNichtFreigeschalteterRegion() {
        jdbc.update("delete from region_freischaltung where stufe = 'ANGEBOT_UND_VORTEILE'");
        neueAnfrage();
    }

    @Angenommen("eine Pilot-Anfrage für eine bestehende mitgliedslose Marke vorliegt")
    public void anfrageFuerBestehendeMitgliedsloseMarke() {
        markenName = "Beispielmarke " + UUID.randomUUID();
        UUID markeId = UUID.randomUUID();
        jdbc.update("""
                insert into organisation (id, typ, name, slug, status, sponsor_branche)
                values (?, 'UNTERNEHMEN', ?, ?, 'VERIFIED', 'ANDERE')
                """, markeId, markenName, "e2e-marke-" + markeId);
        jdbc.update("""
                insert into sponsor_profil (organisation_id, sponsor_art, marke_pilot_zugang)
                values (?, 'MARKE', true)
                """, markeId);

        anfrageId = UUID.randomUUID();
        email = "pilot-marke-" + UUID.randomUUID().toString().substring(0, 8) + "@e2e.test";
        adminId = neuerAdmin();
        Instant jetzt = Instant.now();
        zusageErfolgreich = false;
        jdbc.update("""
                insert into pilot_anfrage
                    (id, rolle, organisations_name, sponsor_art, plz, ort, vorname, nachname, email,
                     updates, status, eingereicht_am, aktualisiert_am)
                values (?, 'SPONSOR', ?, 'MARKE', '8000', 'Beispielort', 'Beispiel', 'Kontakt',
                        ?, false, 'NEU', ?, ?)
                """, anfrageId, markenName, email, Timestamp.from(jetzt), Timestamp.from(jetzt));
    }

    @Angenommen("die Verwaltung die Anfrage zusagt")
    public void sageAnfrageZu() {
        entscheideZusage();
    }

    @Wenn("die Verwaltung ohne Markenbestätigung zusagt")
    public void sageOhneMarkenbestaetigungZu() {
        assertThat(verwaltung.sageZu(anfrageId, adminId, false))
                .isEqualTo(PilotAnfrageZusageErgebnis.MARKENZUORDNUNG_BESTAETIGEN);
    }

    @Wenn("die Verwaltung die Einladung erneut sendet")
    public void erneuereEinladung() {
        verwaltung.erneuereEinladung(anfrageId, adminId);
    }

    @Dann("ist die Organisation geprüft und die Kontaktperson als Eigentümerin eingeladen")
    public void organisationUndEinladungSindAngelegt() {
        assertThat(zusageErfolgreich).isTrue();
        UUID organisationId = organisationId();
        assertThat(jdbc.queryForObject(
                "select status from organisation where id = ?", String.class, organisationId))
                .isEqualTo("VERIFIED");
        assertThat(jdbc.queryForObject(
                "select sportart from organisation where id = ?", String.class, organisationId))
                .isEqualTo("BALLSPORT");
        var einladung = einladungRepository.findByOrgIdAndEmail(organisationId, email).orElseThrow();
        assertThat(einladung.getRolle().name()).isEqualTo("ORG_OWNER");
        assertThat(mailVersand.nachrichten().stream()
                .anyMatch(mail -> mail.empfaenger().equals(email))).isTrue();
    }

    @Dann("liegt das Probepaket als Entwurf bereit und ist noch kein Paket")
    public void probepaketEntwurfLiegtBereit() {
        assertThat(zusageErfolgreich).isTrue();
        UUID organisationId = organisationId();
        assertThat(jdbc.queryForObject(
                "select count(*) from paket_entwurf where organisation_id = ? and status = 'BEREIT'",
                Integer.class, organisationId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select count(*) from sponsoring_paket p join projekt pr on pr.id = p.projekt_id "
                        + "where pr.org_id = ?", Integer.class, organisationId)).isZero();
    }

    @Dann("ist kein Probepaket-Entwurf vorhanden")
    public void keinProbepaketEntwurf() {
        UUID organisationId = organisationId();
        assertThat(jdbc.queryForObject(
                "select count(*) from paket_entwurf where organisation_id = ?", Integer.class, organisationId))
                .isZero();
    }

    @Wenn("der Verein den Paketentwurf bestätigt")
    public void vereinBestaetigtPaketentwurf() throws Exception {
        UUID organisationId = organisationId();
        UUID entwurfId = jdbc.queryForObject(
                "select id from paket_entwurf where organisation_id = ? and status = 'BEREIT'",
                UUID.class, organisationId);
        assertThat(jdbc.queryForObject(
                "select count(*) from sponsoring_paket p join projekt pr on pr.id = p.projekt_id "
                        + "where pr.org_id = ?", Integer.class, organisationId)).isZero();

        AppUser vereinBenutzer = new AppUser();
        vereinBenutzer.setEmail(email);
        vereinBenutzer.setAnzeigename("Beispiel Kontakt");
        vereinBenutzer.setPasswortHash("test-hash");
        appUserRepository.saveAndFlush(vereinBenutzer);
        mitgliedschaftService.fuegeHinzu(organisationId, vereinBenutzer.getId(), Rolle.ORG_OWNER, null);

        var projekt = projektService.erstelleAusFormAlsView(
                organisationId, "Beispielprojekt Probepaket", null, "BALLSPORT", "Beispielort", null, null);
        mockMvc.perform(post("/organisationen/{orgSlug}/projekte/{projektSlug}/paket-entwuerfe/{entwurfId}/uebernehmen",
                        jdbc.queryForObject("select slug from organisation where id = ?", String.class, organisationId),
                        projekt.slug(), entwurfId)
                        .with(user(email))
                        .with(csrf()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/organisationen/{orgSlug}/projekte/{projektSlug}/pakete/speichern",
                        jdbc.queryForObject("select slug from organisation where id = ?", String.class, organisationId),
                        projekt.slug())
                        .with(user(email))
                        .with(csrf())
                        .param("entwurfId", entwurfId.toString())
                        .param("name", "Beispiel-Probepaket")
                        .param("gegenleistungenListe[0].typCode", "stand")
                        .param("gegenleistungenListe[0].reichweitePersonen", "50")
                        .param("gegenleistungenListe[0].verfuegbarkeit", "Einmal pro Saison")
                        .param("gegenleistungenListe[1].typCode", "trikot")
                        .param("gegenleistungenListe[1].reichweitePersonen", "200")
                        .param("gegenleistungenListe[1].verfuegbarkeit", "Während der Saison"))
                .andExpect(status().is3xxRedirection());
    }

    @Dann("ist das bestätigte Probepaket gespeichert und der Entwurf übernommen")
    public void bestaetigtesProbepaketIstUebernommen() {
        UUID organisationId = organisationId();
        assertThat(jdbc.queryForObject(
                "select count(*) from sponsoring_paket p join projekt pr on pr.id = p.projekt_id "
                        + "where pr.org_id = ? and p.name = 'Beispiel-Probepaket'", Integer.class, organisationId))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select count(*) from paket_entwurf where organisation_id = ? and status = 'UEBERNOMMEN'",
                Integer.class, organisationId)).isEqualTo(1);
    }

    @Dann("ist der alte Einladungslink ungültig und der neue sieben Tage gültig")
    public void einladungIstErneuert() {
        UUID organisationId = organisationId();
        assertThat(zusageErfolgreich).isTrue();
        var einladung = einladungRepository.findByOrgIdAndEmail(organisationId, email).orElseThrow();
        assertThat(einladung.getToken()).isNotEqualTo(alterToken);
        assertThat(einladungRepository.findByToken(alterToken)).isEmpty();
        assertThat(einladung.getGueltigBis()).isAfter(Instant.now().plusSeconds(6 * 24 * 60 * 60))
                .isBefore(Instant.now().plusSeconds(8 * 24 * 60 * 60));
    }

    @Dann("ist die Anfrage vorgemerkt, keine Organisation angelegt und die Kontaktperson informiert")
    public void anfrageIstVorgemerkt() {
        assertThat(zusageErfolgreich).isFalse();
        assertThat(jdbc.queryForObject(
                "select status from pilot_anfrage where id = ?", String.class, anfrageId))
                .isEqualTo(PilotAnfrageStatus.VORGEMERKT.name());
        assertThat(jdbc.queryForObject(
                "select count(*) from organisation where name = 'Beispielverein Zugang'", Integer.class)).isZero();
        assertThat(mailVersand.nachrichten().stream()
                .anyMatch(mail -> mail.empfaenger().equals(email)
                        && mail.inhalt().contains("Region freigeschaltet"))).isTrue();
    }

    @Dann("bleibt die Anfrage unverändert und es entsteht keine Einladung an die Marke")
    public void anfrageBleibtUnveraendertUndKeineMarkeneinladung() {
        assertThat(jdbc.queryForObject(
                "select status from pilot_anfrage where id = ?", String.class, anfrageId))
                .isEqualTo(PilotAnfrageStatus.NEU.name());
        assertThat(jdbc.queryForObject(
                "select count(*) from einladung where email = ?", Integer.class, email)).isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from mitgliedschaft m join organisation o on o.id = m.org_id "
                        + "where o.name = ?", Integer.class, markenName)).isZero();
    }

    private void neueAnfrage() {
        mailVersand.leere();
        anfrageId = UUID.randomUUID();
        email = "pilot-" + UUID.randomUUID().toString().substring(0, 8) + "@e2e.test";
        adminId = neuerAdmin();
        Instant jetzt = Instant.now();
        zusageErfolgreich = false;
        alterToken = null;
        jdbc.update("""
                insert into pilot_anfrage
                    (id, rolle, organisations_name, bereich, plz, ort, vorname, nachname, email,
                     updates, status, eingereicht_am, aktualisiert_am)
                values (?, 'VEREIN', 'Beispielverein Zugang', 'BALLSPORT', '8000', 'Beispielort',
                        'Beispiel', 'Kontakt', ?, false, 'NEU', ?, ?)
                """, anfrageId, email, Timestamp.from(jetzt), Timestamp.from(jetzt));
    }

    private UUID neuerAdmin() {
        AppUser admin = new AppUser();
        admin.setEmail("pilot-admin-" + UUID.randomUUID() + "@e2e.test");
        admin.setAnzeigename("Beispiel Admin");
        admin.setPasswortHash("test-hash");
        admin.setPlatformRolle(PlatformRolle.PLATFORM_ADMIN);
        return appUserRepository.saveAndFlush(admin).getId();
    }

    private UUID organisationId() {
        return jdbc.queryForObject(
                "select organisation_id from pilot_anfrage where id = ?", UUID.class, anfrageId);
    }

    private void entscheideZusage() {
        zusageErfolgreich = verwaltung.sageZu(anfrageId, adminId, false)
                == PilotAnfrageZusageErgebnis.ZUGESAGT;
        if (zusageErfolgreich) {
            UUID organisationId = organisationId();
            alterToken = einladungRepository.findByOrgIdAndEmail(organisationId, email)
                    .orElseThrow().getToken();
        }
    }
}
