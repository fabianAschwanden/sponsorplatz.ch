package ch.sponsorplatz.e2e;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.einladung.EinladungRepository;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageVerwaltungService;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageZusageErgebnis;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;

import java.time.Instant;
import java.sql.Timestamp;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

public class PilotAnfrageZugangSteps {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private PilotAnfrageVerwaltungService verwaltung;
    @Autowired private EinladungRepository einladungRepository;
    @Autowired private E2EMailCaptureConfig.CapturingMailVersand mailVersand;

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
        var einladung = einladungRepository.findByOrgIdAndEmail(organisationId, email).orElseThrow();
        assertThat(einladung.getRolle().name()).isEqualTo("ORG_OWNER");
        assertThat(mailVersand.nachrichten().stream()
                .anyMatch(mail -> mail.empfaenger().equals(email))).isTrue();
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
