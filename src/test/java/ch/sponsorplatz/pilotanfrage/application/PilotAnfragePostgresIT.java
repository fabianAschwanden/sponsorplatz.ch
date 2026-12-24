package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageBereich;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageStatus;
import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.einladung.EinladungRepository;
import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageVerwaltungService;
import ch.sponsorplatz.projekt.ProjektService;
import ch.sponsorplatz.projekt.SponsoringPaketService;
import ch.sponsorplatz.region.application.RegionService;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import ch.sponsorplatz.shared.config.Formular;
import ch.sponsorplatz.shared.config.FormularDrosselungService;
import ch.sponsorplatz.shared.mail.MailVersand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("prod")
@Import(PilotAnfragePostgresIT.TestClockConfig.class)
class PilotAnfragePostgresIT {

    private static final Instant START = Instant.parse("2026-11-27T05:00:00Z");
    private static final String COMMIT_CONSTRAINT = "pilot_anfrage_commit_test_fk";
    private static final String COMMIT_MARKER_TABLE = "pilot_anfrage_commit_marker";

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "pilot_anfrage_postgres");
    }

    @Autowired private PilotAnfrageService pilotAnfrageService;
    @Autowired private PilotAnfrageVerwaltungService verwaltungService;
    @Autowired private PilotPaketEntwurfService paketEntwurfService;
    @Autowired private ProjektService projektService;
    @Autowired private SponsoringPaketService paketService;
    @Autowired private FormularDrosselungService drosselung;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private EinladungRepository einladungRepository;
    @Autowired private MitgliedschaftService mitgliedschaftService;
    @Autowired private MutableClock clock;
    @MockitoBean private MailVersand mailVersand;
    @MockitoBean private RegionService regionService;

    @BeforeEach
    void setzeDatenbankUndUhrZurueck() {
        jdbc.update("delete from paket_entwurf");
        jdbc.update("delete from pilot_anfrage");
        jdbc.update("delete from einwilligung");
        jdbc.update("delete from formular_drosselung");
        clock.setInstant(START);
        reset(mailVersand);
        reset(regionService);
    }

    @Test
    void speichertAktualisiertInnerhalbVonZehnMinutenUndLegtDanachEineNeueAnfrageAn() {
        assertThat(pilotAnfrageService.speichere(
                eingabe("pilot-postgres@example.test", "Beispielverein"), "198.51.100.10"))
                .isTrue();
        UUID ersteId = jdbc.queryForObject(
                "select id from pilot_anfrage where email = ?", UUID.class, "pilot-postgres@example.test");

        clock.setInstant(START.plusSeconds(9 * 60));
        assertThat(pilotAnfrageService.speichere(eingabe("PILOT-POSTGRES@example.test", "Beispielverein"),
                "198.51.100.10")).isTrue();
        UUID aktualisierteId = jdbc.queryForObject(
                "select id from pilot_anfrage where email = ?", UUID.class, "pilot-postgres@example.test");

        clock.setInstant(START.plusSeconds(20 * 60));
        assertThat(pilotAnfrageService.speichere(eingabe("pilot-postgres@example.test", "Beispielverein"),
                "198.51.100.10")).isTrue();

        assertThat(aktualisierteId).isEqualTo(ersteId);
        assertThat(jdbc.queryForObject(
                "select count(*) from pilot_anfrage where email = ?", Integer.class, "pilot-postgres@example.test"))
                .isEqualTo(2);
        assertThat(jdbc.queryForObject(
                "select count(*) from einwilligung e join pilot_anfrage p on e.bezug_id = p.id "
                        + "where e.bezug_art = 'PILOT_ANFRAGE' and p.email = ?",
                Integer.class, "pilot-postgres@example.test"))
                .isEqualTo(3);
    }

    @Test
    void erlaubtZehnEingabenJeAdresseUndSechzigJeFormular() {
        for (int nummer = 0; nummer < 10; nummer++) {
            assertThat(drosselung.erfasseEingabe(Formular.PILOT, "203.0.113.8")).isTrue();
        }
        assertThat(drosselung.erfasseEingabe(Formular.PILOT, "203.0.113.8")).isFalse();

        jdbc.update("delete from formular_drosselung");
        for (int nummer = 1; nummer <= 60; nummer++) {
            assertThat(drosselung.erfasseEingabe(Formular.PILOT, "198.51.100." + nummer)).isTrue();
        }
        assertThat(drosselung.erfasseEingabe(Formular.PILOT, "198.51.100.61")).isFalse();
    }

    @Test
    void fehlgeschlagenerCommitVersendetKeineBenachrichtigung() {
        jdbc.execute("drop table if exists " + COMMIT_MARKER_TABLE);
        jdbc.execute("create table " + COMMIT_MARKER_TABLE + " (id UUID primary key)");
        jdbc.execute("alter table pilot_anfrage add constraint " + COMMIT_CONSTRAINT
                + " foreign key (id) references " + COMMIT_MARKER_TABLE
                + " (id) deferrable initially deferred not valid");
        try {
            TransactionTemplate transaction = new TransactionTemplate(transactionManager);

            assertThatThrownBy(() -> transaction.executeWithoutResult(status ->
                    assertThat(pilotAnfrageService.speichere(
                            eingabe("commit-fehler@example.test", "Commit-Fehler"), "198.51.100.20")).isTrue()))
                    .isInstanceOf(RuntimeException.class);

            verifyNoInteractions(mailVersand);
            assertThat(jdbc.queryForObject(
                    "select count(*) from pilot_anfrage where email = ?", Integer.class, "commit-fehler@example.test"))
                    .isZero();
        } finally {
            jdbc.execute("alter table pilot_anfrage drop constraint if exists " + COMMIT_CONSTRAINT);
            jdbc.execute("drop table if exists " + COMMIT_MARKER_TABLE);
        }
    }

    @Test
    void zusageLegtGepruefteOrganisationEigentuemerEinladungUndAuditAnUndIstEinmalig() {
        UUID anfrageId = neuePilotAnfrage("Zugang Verein", "zugang-" + UUID.randomUUID() + "@example.test");
        UUID adminId = neuerAdmin();
        String email = jdbc.queryForObject(
                "select email from pilot_anfrage where id = ?", String.class, anfrageId);
        when(regionService.istFreigeschaltet(
                ch.sponsorplatz.region.domain.Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(true);

        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(status -> {
            assertThat(verwaltungService.sageZu(anfrageId, adminId, false))
                    .isEqualTo(PilotAnfrageZusageErgebnis.ZUGESAGT);
            verifyNoInteractions(mailVersand);
        });

        assertThat(jdbc.queryForObject(
                "select status from pilot_anfrage where id = ?", String.class, anfrageId))
                .isEqualTo(PilotAnfrageStatus.ZUGESAGT.name());
        UUID organisationId = jdbc.queryForObject(
                "select organisation_id from pilot_anfrage where id = ?", UUID.class, anfrageId);
        assertThat(jdbc.queryForObject(
                "select status from organisation where id = ?", String.class, organisationId))
                .isEqualTo(OrgStatus.VERIFIED.name());
        assertThat(jdbc.queryForObject(
                "select zefix_uid from organisation where id = ?", String.class, organisationId))
                .isEqualTo("CHE-123.456.789");
        assertThat(jdbc.queryForObject(
                "select rolle from einladung where org_id = ? and email = ?", String.class,
                organisationId, email)).isEqualTo("ORG_OWNER");
        var einladung = einladungRepository.findByOrgIdAndEmail(organisationId, email).orElseThrow();
        String alterToken = einladung.getToken();
        assertThat(einladung.getGueltigBis()).isEqualTo(START.plusSeconds(7 * 24 * 60 * 60));
        assertThat(jdbc.queryForObject(
                "select count(*) from audit_log where ziel_id = ? and benutzer_id = ? "
                        + "and aktion = 'PILOT_ANFRAGE_ZUGESAGT' and zeitpunkt is not null",
                Integer.class, anfrageId, adminId)).isEqualTo(1);
        verify(mailVersand).sendeHtml(eq(email), anyString(), anyString());

        clock.setInstant(START.plusSeconds(2 * 24 * 60 * 60));
        verwaltungService.erneuereEinladung(anfrageId, adminId);
        var erneuerteEinladung = einladungRepository.findByOrgIdAndEmail(organisationId, email).orElseThrow();
        assertThat(erneuerteEinladung.getToken()).isNotEqualTo(alterToken);
        assertThat(erneuerteEinladung.getGueltigBis()).isEqualTo(START.plusSeconds(9 * 24 * 60 * 60));
        assertThat(einladungRepository.findByToken(alterToken)).isEmpty();

        assertThatThrownBy(() -> verwaltungService.sageZu(anfrageId, adminId, false))
                .isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.queryForObject(
                "select count(*) from organisation where id = ?", Integer.class, organisationId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select count(*) from paket_entwurf where pilot_anfrage_id = ?", Integer.class, anfrageId)).isZero();
    }

    @Test
    void zusageLegtProbepaketAlsEntwurfAbUndUebernahmeErstelltErstDannDasPaket() {
        String email = "probepaket-" + UUID.randomUUID() + "@example.test";
        UUID anfrageId = neuePilotAnfrageMitProbepaket("Beispiel Probepaket", email);
        UUID adminId = neuerAdmin();
        when(regionService.istFreigeschaltet(
                ch.sponsorplatz.region.domain.Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(true);

        assertThat(verwaltungService.sageZu(anfrageId, adminId, false))
                .isEqualTo(PilotAnfrageZusageErgebnis.ZUGESAGT);

        UUID organisationId = jdbc.queryForObject(
                "select organisation_id from pilot_anfrage where id = ?", UUID.class, anfrageId);
        UUID entwurfId = jdbc.queryForObject(
                "select id from paket_entwurf where pilot_anfrage_id = ?", UUID.class, anfrageId);
        assertThat(jdbc.queryForObject(
                "select status from paket_entwurf where id = ?", String.class, entwurfId)).isEqualTo("BEREIT");
        assertThat(jdbc.queryForObject(
                "select paketname from paket_entwurf where id = ?", String.class, entwurfId))
                .isEqualTo("Beispielpaket");
        assertThat(jdbc.queryForObject(
                "select count(*) from sponsoring_paket sp join projekt p on p.id = sp.projekt_id "
                        + "where p.org_id = ?", Integer.class, organisationId)).isZero();

        AppUser mitglied = neuerBenutzer();
        mitgliedschaftService.fuegeHinzu(organisationId, mitglied.getId(), Rolle.ORG_OWNER, null);
        assertThat(paketEntwurfService.findeBereiteFuerOrganisationen(
                List.of(organisationId), mitglied.getEmail())).hasSize(1);

        var projekt = projektService.erstelleAusFormAlsView(
                organisationId, "Beispielprojekt", null, "Sport", "Beispielort", null, null);
        paketService.erstelleNachProjektSlug(projekt.slug(), "Beispielpaket", null, null, List.of(
                new GegenleistungEingabe("stand", 40, null, "Einmal pro Saison"),
                new GegenleistungEingabe("trikot", 200, null, "Während der Saison")));
        paketEntwurfService.markiereUebernommen(organisationId, entwurfId, mitglied.getEmail());

        assertThat(jdbc.queryForObject(
                "select status from paket_entwurf where id = ?", String.class, entwurfId))
                .isEqualTo("UEBERNOMMEN");
        UUID paketId = jdbc.queryForObject(
                "select id from sponsoring_paket where projekt_id = ?", UUID.class, projekt.id());
        assertThat(jdbc.queryForObject(
                "select count(*) from gegenleistung where paket_id = ?", Integer.class, paketId)).isEqualTo(2);
        assertThat(jdbc.queryForObject(
                "select uebernommen_am from paket_entwurf where id = ?", Timestamp.class, entwurfId))
                .isNotNull();
    }

    @Test
    void nichtFreigeschalteteRegionWirdVorgemerktUndPerMailGemeldet() {
        String email = "vorgemerkt-" + UUID.randomUUID() + "@example.test";
        UUID anfrageId = neuePilotAnfrage("Vorgemerkter Verein", email);
        UUID adminId = neuerAdmin();
        when(regionService.istFreigeschaltet(
                ch.sponsorplatz.region.domain.Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(false);

        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(status -> {
            assertThat(verwaltungService.sageZu(anfrageId, adminId, false))
                    .isEqualTo(PilotAnfrageZusageErgebnis.VORGEMERKT);
            verifyNoInteractions(mailVersand);
        });

        assertThat(jdbc.queryForObject(
                "select status from pilot_anfrage where id = ?", String.class, anfrageId))
                .isEqualTo(PilotAnfrageStatus.VORGEMERKT.name());
        assertThat(jdbc.queryForObject(
                "select count(*) from organisation where name = 'Vorgemerkter Verein'", Integer.class)).isZero();
        verify(mailVersand).sendeHtml(eq(email), anyString(), anyString());
    }

    @Test
    void fehlgeschlageneEinladungRolltOrganisationUndZusageZurueck() {
        UUID anfrageId = neuePilotAnfrage("Transaktion Verein", "ungueltige-email");
        UUID adminId = neuerAdmin();
        when(regionService.istFreigeschaltet(
                ch.sponsorplatz.region.domain.Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(true);

        assertThatThrownBy(() -> verwaltungService.sageZu(anfrageId, adminId, false))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(jdbc.queryForObject(
                "select status from pilot_anfrage where id = ?", String.class, anfrageId))
                .isEqualTo(PilotAnfrageStatus.NEU.name());
        assertThat(jdbc.queryForObject(
                "select count(*) from organisation where name = 'Transaktion Verein'", Integer.class)).isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from audit_log where ziel_id = ?", Integer.class, anfrageId)).isZero();
        verifyNoInteractions(mailVersand);
    }

    @Test
    void markeMitMitgliedernWirdAbgelehntUndPilotAnfrageBleibtUnveraendert() {
        UUID adminId = neuerAdmin();
        UUID markeId = neueMarke("Bestehende Marke " + UUID.randomUUID(), true);
        AppUser mitglied = neuerBenutzer();
        mitgliedschaftService.fuegeHinzu(markeId, mitglied.getId(), Rolle.ORG_OWNER, null);
        String email = "marke-mitglied-" + UUID.randomUUID() + "@example.test";
        UUID anfrageId = neueMarkenAnfrage(jdbc.queryForObject(
                "select name from organisation where id = ?", String.class, markeId), email);
        when(regionService.istFreigeschaltet(
                ch.sponsorplatz.region.domain.Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(true);

        assertThat(verwaltungService.sageZu(anfrageId, adminId, true))
                .isEqualTo(PilotAnfrageZusageErgebnis.MARKE_HAT_MITGLIEDER);

        assertThat(jdbc.queryForObject(
                "select status from pilot_anfrage where id = ?", String.class, anfrageId))
                .isEqualTo(PilotAnfrageStatus.NEU.name());
        assertThat(jdbc.queryForObject(
                "select count(*) from einladung where org_id = ? and email = ?", Integer.class, markeId, email))
                .isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from mitgliedschaft where org_id = ?", Integer.class, markeId))
                .isEqualTo(1);
    }

    @Test
    void mitgliedsloseMarkeWirdOhneBestaetigungNichtZugeordnet() {
        UUID adminId = neuerAdmin();
        UUID markeId = neueMarke("Mitgliedslose Marke " + UUID.randomUUID(), false);
        String email = "marke-ohne-bestaetigung-" + UUID.randomUUID() + "@example.test";
        UUID anfrageId = neueMarkenAnfrage(jdbc.queryForObject(
                "select name from organisation where id = ?", String.class, markeId), email);

        assertThat(verwaltungService.sageZu(anfrageId, adminId, false))
                .isEqualTo(PilotAnfrageZusageErgebnis.MARKENZUORDNUNG_BESTAETIGEN);

        assertThat(jdbc.queryForObject(
                "select status from pilot_anfrage where id = ?", String.class, anfrageId))
                .isEqualTo(PilotAnfrageStatus.NEU.name());
        assertThat(jdbc.queryForObject(
                "select count(*) from einladung where org_id = ? and email = ?", Integer.class, markeId, email))
                .isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from mitgliedschaft where org_id = ?", Integer.class, markeId))
                .isZero();
    }

    @Test
    void mitgliedsloseMarkeWirdNachAusdruecklicherBestaetigungZugeordnet() {
        UUID adminId = neuerAdmin();
        UUID markeId = neueMarke("Bestaetigte Marke " + UUID.randomUUID(), true);
        String email = "marke-bestaetigt-" + UUID.randomUUID() + "@example.test";
        UUID anfrageId = neueMarkenAnfrage(jdbc.queryForObject(
                "select name from organisation where id = ?", String.class, markeId), email);
        when(regionService.istFreigeschaltet(
                ch.sponsorplatz.region.domain.Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(true);

        assertThat(verwaltungService.sageZu(anfrageId, adminId, true))
                .isEqualTo(PilotAnfrageZusageErgebnis.ZUGESAGT);

        assertThat(jdbc.queryForObject(
                "select organisation_id from pilot_anfrage where id = ?", UUID.class, anfrageId))
                .isEqualTo(markeId);
        assertThat(jdbc.queryForObject(
                "select rolle from einladung where org_id = ? and email = ?", String.class, markeId, email))
                .isEqualTo(Rolle.ORG_OWNER.name());
        assertThat(jdbc.queryForObject(
                "select details from audit_log where ziel_id = ? and aktion = 'PILOT_ANFRAGE_ZUGESAGT'",
                String.class, anfrageId)).contains("Zuordnung bestehende Marke organisation_id=" + markeId);
        assertThat(jdbc.queryForObject(
                "select count(*) from paket_entwurf where pilot_anfrage_id = ?", Integer.class, anfrageId)).isZero();
    }

    private PilotAnfrageEingabe eingabe(String email, String organisationsName) {
        return new PilotAnfrageEingabe(
                PilotAnfrageRolle.VEREIN, organisationsName, PilotAnfrageBereich.BALLSPORT, null,
                "8000", "Beispielort", "Beispiel", "Kontakt", email,
                "", "", "", "", "", "", "", "", "", "", "", false);
    }

    private UUID neuePilotAnfrage(String name, String email) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into pilot_anfrage
                    (id, rolle, organisations_name, bereich, plz, ort, vorname, nachname, email, uid,
                     updates, status, eingereicht_am, aktualisiert_am)
                values (?, 'VEREIN', ?, 'BALLSPORT', '8000', 'Beispielort', 'Beispiel', 'Kontakt',
                        ?, 'CHE-123.456.789', false, 'NEU', ?, ?)
                """, id, name, email, Timestamp.from(START), Timestamp.from(START));
        return id;
    }

    private UUID neuePilotAnfrageMitProbepaket(String name, String email) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into pilot_anfrage
                    (id, rolle, organisations_name, bereich, plz, ort, vorname, nachname, email,
                     paketname, gegenleistungen, updates, status, eingereicht_am, aktualisiert_am)
                values (?, 'VEREIN', ?, 'BALLSPORT', '8000', 'Beispielort', 'Beispiel', 'Kontakt',
                        ?, 'Beispielpaket', 'stand, trikot', false, 'NEU', ?, ?)
                """, id, name, email, Timestamp.from(START), Timestamp.from(START));
        return id;
    }

    private UUID neueMarkenAnfrage(String name, String email) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into pilot_anfrage
                    (id, rolle, organisations_name, sponsor_art, plz, ort, vorname, nachname, email,
                     updates, status, eingereicht_am, aktualisiert_am)
                values (?, 'SPONSOR', ?, 'MARKE', '8000', 'Beispielort', 'Beispiel', 'Kontakt',
                        ?, false, 'NEU', ?, ?)
                """, id, name, email, Timestamp.from(START), Timestamp.from(START));
        return id;
    }

    private UUID neueMarke(String name, boolean mitPilotZugang) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into organisation (id, typ, name, slug, status, sponsor_branche)
                values (?, 'UNTERNEHMEN', ?, ?, 'VERIFIED', 'ANDERE')
                """, id, name, "pilot-marke-" + id);
        jdbc.update("""
                insert into sponsor_profil (organisation_id, sponsor_art, marke_pilot_zugang)
                values (?, 'MARKE', ?)
                """, id, mitPilotZugang);
        return id;
    }

    private AppUser neuerBenutzer() {
        AppUser user = new AppUser();
        user.setEmail("pilot-markenmitglied-" + UUID.randomUUID() + "@example.test");
        user.setAnzeigename("Beispielmitglied");
        user.setPasswortHash("test-hash");
        return appUserRepository.saveAndFlush(user);
    }

    private UUID neuerAdmin() {
        AppUser admin = new AppUser();
        admin.setEmail("pilot-admin-" + UUID.randomUUID() + "@example.test");
        admin.setAnzeigename("Plattform-Admin");
        admin.setPasswortHash("test-hash");
        admin.setPlatformRolle(PlatformRolle.PLATFORM_ADMIN);
        return appUserRepository.saveAndFlush(admin).getId();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TestClockConfig {

        @Bean
        @Primary
        MutableClock pilotAnfrageTestClock() {
            return new MutableClock(START);
        }
    }

    static class MutableClock extends Clock {

        private final AtomicReference<Instant> instant;
        private final ZoneId zone;

        MutableClock(Instant initial) {
            this(new AtomicReference<>(initial), ZoneOffset.UTC);
        }

        private MutableClock(AtomicReference<Instant> instant, ZoneId zone) {
            this.instant = instant;
            this.zone = zone;
        }

        void setInstant(Instant neuerZeitpunkt) {
            instant.set(neuerZeitpunkt);
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId neueZone) {
            return new MutableClock(instant, neueZone);
        }

        @Override
        public Instant instant() {
            return instant.get();
        }
    }
}
