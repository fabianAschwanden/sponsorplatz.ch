package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageBereich;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageStatus;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageAufbewahrungService;
import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.einladung.EinladungRepository;
import ch.sponsorplatz.einladung.EinladungsService;
import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.organisation.SponsorBranche;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageVerwaltungService;
import ch.sponsorplatz.projekt.ProjektService;
import ch.sponsorplatz.projekt.SponsoringPaketService;
import ch.sponsorplatz.region.application.RegionService;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import ch.sponsorplatz.shared.config.Formular;
import ch.sponsorplatz.shared.config.FormularDrosselungService;
import ch.sponsorplatz.shared.mail.MailVersand;
import ch.sponsorplatz.shared.mail.MailNachricht;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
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
import org.awaitility.Awaitility;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("prod")
@Import(PilotAnfragePostgresIT.TestClockConfig.class)
class PilotAnfragePostgresIT {

    private static final Instant START = Instant.parse("2026-11-27T05:00:00Z");
    private static final String COMMIT_CONSTRAINT = "pilot_anfrage_commit_test_fk";
    private static final String COMMIT_MARKER_TABLE = "pilot_anfrage_commit_marker";
    private static final String AUFBEWAHRUNG_BLOCKER_TABLE = "pilot_anfrage_aufbewahrung_blocker";

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "pilot_anfrage_postgres");
    }

    @Autowired private PilotAnfrageService pilotAnfrageService;
    @Autowired private PilotAnfrageAufbewahrungService aufbewahrung;
    @Autowired private PilotEinladungService pilotEinladungService;
    @Autowired private PilotAnfrageVerwaltungService verwaltungService;
    @Autowired private PilotPaketEntwurfService paketEntwurfService;
    @Autowired private ProjektService projektService;
    @Autowired private SponsoringPaketService paketService;
    @Autowired private FormularDrosselungService drosselung;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private OrganisationRepository organisationRepository;
    @Autowired private EinladungRepository einladungRepository;
    @Autowired private EinladungsService einladungsService;
    @Autowired private MitgliedschaftService mitgliedschaftService;
    @Autowired private MutableClock clock;
    @MockitoBean private MailVersand mailVersand;
    @MockitoBean private RegionService regionService;
    private UUID aufbewahrungsOrganisationId;
    private UUID aufbewahrungsBenutzerId;

    @BeforeEach
    void setzeDatenbankUndUhrZurueck() {
        aufbewahrungsOrganisationId = null;
        aufbewahrungsBenutzerId = null;
        jdbc.update("delete from paket_entwurf");
        jdbc.update("delete from pilot_einladung");
        jdbc.update("delete from pilot_anfrage");
        jdbc.update("delete from einwilligung");
        jdbc.update("delete from formular_drosselung");
        clock.setInstant(START);
        reset(mailVersand);
        reset(regionService);
    }

    @AfterEach
    void bereinigeAufbewahrungsOrganisation() {
        if (aufbewahrungsOrganisationId != null) {
            jdbc.update("delete from organisation where id = ?", aufbewahrungsOrganisationId);
        }
        if (aufbewahrungsBenutzerId != null) {
            jdbc.update("delete from app_user where id = ?", aufbewahrungsBenutzerId);
        }
    }

    @Test
    void loeschtNurAbgelaufeneAbgeschlosseneAnfragenMitEinwilligungUndLaesstOrganisationBestehen() {
        Instant stichtag = START.atZone(ZoneOffset.UTC).minus(Period.ofMonths(12)).toInstant();
        Organisation organisation = organisationFuerAufbewahrungstest();
        UUID alteZusage = neueAnfrageFuerAufbewahrungstest(
                "ZUGESAGT", stichtag.minusSeconds(1), organisation.getId());
        UUID alteAbsage = neueAnfrageFuerAufbewahrungstest(
                "ABGELEHNT", stichtag.minusSeconds(1), null);
        UUID aktuelleZusage = neueAnfrageFuerAufbewahrungstest(
                "ZUGESAGT", stichtag.plusSeconds(1), null);
        UUID neueAnfrage = neueAnfrageFuerAufbewahrungstest(
                "NEU", stichtag.minus(Duration.ofDays(730)), null);
        UUID vorgemerkteAnfrage = neueAnfrageFuerAufbewahrungstest(
                "VORGEMERKT", stichtag.minus(Duration.ofDays(730)), null);

        assertThat(aufbewahrung.bereinigeAbgeschlosseneAnfragen()).isEqualTo(2);
        assertThat(jdbc.queryForObject(
                "select count(*) from pilot_anfrage where id in (?, ?)",
                Integer.class, alteZusage, alteAbsage)).isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from pilot_anfrage where id in (?, ?, ?)",
                Integer.class, aktuelleZusage, neueAnfrage, vorgemerkteAnfrage)).isEqualTo(3);
        assertThat(jdbc.queryForObject(
                "select count(*) from einwilligung where bezug_id in (?, ?, ?, ?, ?)",
                Integer.class, alteZusage, alteAbsage, aktuelleZusage, neueAnfrage, vorgemerkteAnfrage))
                .isEqualTo(3);
        assertThat(organisationRepository.existsById(organisation.getId())).isTrue();
    }

    @Test
    void fehlerImFolgestapelLaesstBereitsGeloeschtenStapelBestehen() {
        Instant stichtag = START.atZone(ZoneOffset.UTC).minus(Period.ofMonths(12)).toInstant();
        List<Object[]> anfragen = new java.util.ArrayList<>();
        for (int nummer = 0; nummer < 501; nummer++) {
            UUID id = UUID.randomUUID();
            Instant aktualisiertAm = stichtag.minusSeconds(nummer == 500 ? 1 : 2);
            anfragen.add(new Object[] {
                    id, "Aufbewahrung-" + id, "batch-" + id + "@example.test", "ZUGESAGT",
                    Timestamp.from(aktualisiertAm), Timestamp.from(aktualisiertAm)
            });
        }
        jdbc.batchUpdate("""
                insert into pilot_anfrage
                    (id, rolle, organisations_name, plz, ort, vorname, nachname, email, updates,
                     status, eingereicht_am, aktualisiert_am)
                values (?, 'VEREIN', ?, '8000', 'Beispielort', 'Beispiel', 'Kontakt', ?, false,
                        ?, ?, ?)
                """, anfragen);
        UUID anfrageImFolgestapel = (UUID) anfragen.getLast()[0];

        jdbc.execute("create table " + AUFBEWAHRUNG_BLOCKER_TABLE
                + " (anfrage_id UUID primary key references pilot_anfrage(id))");
        try {
            jdbc.update("insert into " + AUFBEWAHRUNG_BLOCKER_TABLE + " (anfrage_id) values (?)",
                    anfrageImFolgestapel);

            assertThatThrownBy(aufbewahrung::bereinigeAbgeschlosseneAnfragen)
                    .isInstanceOf(RuntimeException.class);

            assertThat(jdbc.queryForObject(
                    "select count(*) from pilot_anfrage where aktualisiert_am = ?",
                    Integer.class, Timestamp.from(stichtag.minusSeconds(2)))).isZero();
            assertThat(jdbc.queryForObject("select count(*) from pilot_anfrage", Integer.class)).isEqualTo(1);
            assertThat(jdbc.queryForObject(
                    "select count(*) from pilot_anfrage where id = ?", Integer.class, anfrageImFolgestapel))
                    .isEqualTo(1);
        } finally {
            jdbc.execute("drop table if exists " + AUFBEWAHRUNG_BLOCKER_TABLE);
        }
    }

    @Test
    void loeschtZugesagteAnfrageMitEntwurfUndAngenommenenEinladungenNachZwoelfMonaten() {
        TestSponsor sponsor = neuerSponsor();
        String email = "aufbewahrung-" + UUID.randomUUID() + "@example.test";
        pilotEinladungService.erstelle(sponsor.id(), sponsor.email(),
                new PilotEinladungEingabe("Beispielverein", email, "Willkommen"));
        org.mockito.ArgumentCaptor<MailNachricht> mailText =
                org.mockito.ArgumentCaptor.forClass(MailNachricht.class);
        Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                verify(mailVersand).sende(eq(email), any(MailNachricht.class)));
        verify(mailVersand).sende(eq(email), mailText.capture());
        String mailLink = mailText.getValue().aktion().orElseThrow().url();
        String pilotToken = java.util.regex.Pattern.compile("/pilot\\?einladung=([A-Za-z0-9_-]+)")
                .matcher(mailLink)
                .results()
                .findFirst()
                .orElseThrow()
                .group(1);

        assertThat(pilotAnfrageService.speichereMitRueckmeldung(
                eingabeMitProbepaket(email, "Beispielverein"),
                "198.51.100.91", pilotToken).gespeichert()).isTrue();
        UUID anfrageId = jdbc.queryForObject(
                "select id from pilot_anfrage where email = ?", UUID.class, email);
        assertThat(jdbc.queryForObject(
                "select pilot_anfrage_id from pilot_einladung", UUID.class)).isEqualTo(anfrageId);

        UUID adminId = neuerAdmin();
        when(regionService.istFreigeschaltet(
                ch.sponsorplatz.region.domain.Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(true);
        assertThat(verwaltungService.sageZu(anfrageId, adminId, false))
                .isEqualTo(PilotAnfrageZusageErgebnis.ZUGESAGT);

        UUID organisationId = jdbc.queryForObject(
                "select organisation_id from pilot_anfrage where id = ?", UUID.class, anfrageId);
        aufbewahrungsOrganisationId = organisationId;
        UUID entwurfId = jdbc.queryForObject(
                "select id from paket_entwurf where pilot_anfrage_id = ?", UUID.class, anfrageId);

        AppUser mitglied = new AppUser();
        mitglied.setEmail(email);
        mitglied.setAnzeigename("Beispielmitglied");
        mitglied.setPasswortHash("test-hash");
        mitglied = appUserRepository.saveAndFlush(mitglied);
        aufbewahrungsBenutzerId = mitglied.getId();
        var einladung = einladungRepository.findByOrgIdAndEmail(organisationId, email).orElseThrow();
        einladungsService.nimmAn(einladung.getToken());
        assertThat(einladungRepository.findByOrgIdAndEmail(organisationId, email).orElseThrow().getAngenommenAm())
                .isNotNull();

        var projekt = projektService.erstelleAusFormAlsView(
                organisationId, "Beispielprojekt", null, "Sport", "Beispielort", null, null);
        paketService.erstelleNachProjektSlug(projekt.slug(), "Beispielpaket", null, null, List.of(
                new GegenleistungEingabe("stand", 40, null, "Einmal pro Saison"),
                new GegenleistungEingabe("trikot", 200, null, "Während der Saison")));
        paketEntwurfService.markiereUebernommen(organisationId, entwurfId, email);
        UUID paketId = jdbc.queryForObject(
                "select id from sponsoring_paket where projekt_id = ?", UUID.class, projekt.id());
        assertThat(jdbc.queryForObject(
                "select count(*) from gegenleistung where paket_id = ?", Integer.class, paketId)).isEqualTo(2);

        clock.setInstant(START.atZone(ZoneOffset.UTC).plus(Period.ofMonths(12)).plusSeconds(1).toInstant());
        assertThat(aufbewahrung.bereinigeAbgeschlosseneAnfragen()).isEqualTo(1);

        assertThat(jdbc.queryForObject(
                "select count(*) from pilot_anfrage where id = ?", Integer.class, anfrageId)).isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from paket_entwurf where id = ?", Integer.class, entwurfId)).isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from pilot_einladung where pilot_anfrage_id = ?", Integer.class, anfrageId))
                .isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from einwilligung where bezug_art = 'PILOT_ANFRAGE' and bezug_id = ?",
                Integer.class, anfrageId)).isZero();
        assertThat(organisationRepository.existsById(organisationId)).isTrue();
        assertThat(jdbc.queryForObject(
                "select count(*) from sponsoring_paket where id = ?", Integer.class, paketId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select count(*) from gegenleistung where paket_id = ?", Integer.class, paketId)).isEqualTo(2);
    }

    private Organisation organisationFuerAufbewahrungstest() {
        Organisation organisation = new Organisation();
        organisation.setName("Beispielorganisation");
        organisation.setSlug("aufbewahrung-" + UUID.randomUUID());
        organisation.setTyp(OrgTyp.UNTERNEHMEN);
        organisation.setSponsorBranche(SponsorBranche.ANDERE);
        organisation.setStatus(OrgStatus.VERIFIED);
        Organisation gespeichert = organisationRepository.saveAndFlush(organisation);
        aufbewahrungsOrganisationId = gespeichert.getId();
        return gespeichert;
    }

    private UUID neueAnfrageFuerAufbewahrungstest(String status, Instant geaendertAm, UUID organisationId) {
        UUID id = UUID.randomUUID();
        UUID einwilligungId = UUID.randomUUID();
        jdbc.update("""
                insert into einwilligung (id, bezug_art, bezug_id, zweck, wortlaut, zeitpunkt)
                values (?, 'PILOT_ANFRAGE', ?, 'PILOT', 'Beispielwortlaut', ?)
                """, einwilligungId, id, Timestamp.from(geaendertAm));
        jdbc.update("""
                insert into pilot_anfrage
                    (id, rolle, organisations_name, plz, ort, vorname, nachname, email, updates,
                     status, eingereicht_am, aktualisiert_am, einwilligung_id, organisation_id)
                values (?, 'VEREIN', ?, '8000', 'Beispielort', 'Beispiel', 'Kontakt', ?, false,
                        ?, ?, ?, ?, ?)
                """, id, "Aufbewahrung-" + id, "kontakt-" + id + "@example.test", status,
                Timestamp.from(geaendertAm), Timestamp.from(geaendertAm), einwilligungId, organisationId);
        return id;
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
    void einladungWirdImPostgresGespeichertUndEinmaligMitEinwilligungVerknuepft() {
        TestSponsor sponsor = neuerSponsor();
        String kontaktEmail = "eingeladen-" + UUID.randomUUID() + "@example.test";
        pilotEinladungService.erstelle(sponsor.id(), sponsor.email(),
                new PilotEinladungEingabe("Eingeladener Beispielverein", kontaktEmail, "Willkommen"));

        org.mockito.ArgumentCaptor<MailNachricht> mailText =
                org.mockito.ArgumentCaptor.forClass(MailNachricht.class);
        Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                verify(mailVersand).sende(eq(kontaktEmail), any(MailNachricht.class)));
        verify(mailVersand).sende(eq(kontaktEmail), mailText.capture());
        String mailLink = mailText.getValue().aktion().orElseThrow().url();
        assertThat(mailLink).contains("/pilot?einladung=").doesNotContain(kontaktEmail, "Willkommen");
        String token = java.util.regex.Pattern.compile("/pilot\\?einladung=([A-Za-z0-9_-]+)")
                .matcher(mailLink)
                .results()
                .findFirst()
                .orElseThrow()
                .group(1);
        String gespeicherterHash = jdbc.queryForObject(
                "select token_hash from pilot_einladung", String.class);
        assertThat(gespeicherterHash).hasSize(64).isNotEqualTo(token);
        assertThat(pilotEinladungService.ladeFormular(token)).satisfies(view -> {
            assertThat(view.gueltig()).isTrue();
            assertThat(view.vereinsName()).isEqualTo("Eingeladener Beispielverein");
            assertThat(view.email()).isEqualTo(kontaktEmail);
            assertThat(view.sponsorName()).isEqualTo("Beispielsponsor");
        });

        assertThat(pilotAnfrageService.speichereMitRueckmeldung(
                eingabe(kontaktEmail, "Eingeladener Beispielverein"), "198.51.100.71", token).gespeichert())
                .isTrue();
        UUID anfrageId = jdbc.queryForObject(
                "select id from pilot_anfrage where email = ?", UUID.class, kontaktEmail);
        assertThat(jdbc.queryForObject(
                "select eingeladen_von_sponsor_org_id from pilot_anfrage where id = ?", UUID.class, anfrageId))
                .isEqualTo(sponsor.id());
        assertThat(jdbc.queryForObject(
                "select status from pilot_anfrage where id = ?", String.class, anfrageId)).isEqualTo("NEU");
        assertThat(jdbc.queryForObject(
                "select count(*) from einwilligung where bezug_art = 'PILOT_ANFRAGE' and bezug_id = ?",
                Integer.class, anfrageId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select email from pilot_einladung", String.class)).isNull();
        assertThat(jdbc.queryForObject(
                "select token_hash from pilot_einladung", String.class)).isNull();
        assertThat(jdbc.queryForObject(
                "select status from pilot_einladung", String.class)).isEqualTo("ANGENOMMEN");

        String erneutEingereichteEmail = "erneut-" + UUID.randomUUID() + "@example.test";
        PilotAnfrageSpeicherErgebnis wiederholung = pilotAnfrageService.speichereMitRueckmeldung(
                eingabe(erneutEingereichteEmail, "Unverbundener Beispielverein"),
                "198.51.100.73", token);
        assertThat(wiederholung.gespeichert()).isTrue();
        assertThat(wiederholung.einladungUngueltig()).isTrue();
        assertThat(jdbc.queryForObject(
                "select eingeladen_von_sponsor_org_id from pilot_anfrage where email = ?",
                UUID.class, erneutEingereichteEmail)).isNull();

        UUID adminId = neuerAdmin();
        assertThat(verwaltungService.findeAlle(adminId, null))
                .anySatisfy(view -> assertThat(view.eingeladenVonSponsorName()).isEqualTo("Beispielsponsor"));
    }

    @Test
    void abgelaufenerEinladungstokenErstelltEineNormalePilotAnfrageOhneSponsorbezug() {
        TestSponsor sponsor = neuerSponsor();
        String email = "abgelaufen-" + UUID.randomUUID() + "@example.test";
        pilotEinladungService.erstelle(sponsor.id(), sponsor.email(),
                new PilotEinladungEingabe("Beispielverein abgelaufen", email, null));
        org.mockito.ArgumentCaptor<MailNachricht> mailText =
                org.mockito.ArgumentCaptor.forClass(MailNachricht.class);
        Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                verify(mailVersand).sende(eq(email), any(MailNachricht.class)));
        verify(mailVersand).sende(eq(email), mailText.capture());
        String mailLink = mailText.getValue().aktion().orElseThrow().url();
        String token = java.util.regex.Pattern.compile("/pilot\\?einladung=([A-Za-z0-9_-]+)")
                .matcher(mailLink)
                .results()
                .findFirst()
                .orElseThrow()
                .group(1);

        clock.setInstant(START.plusSeconds(31L * 24 * 60 * 60));
        PilotAnfrageSpeicherErgebnis ergebnis = pilotAnfrageService.speichereMitRueckmeldung(
                eingabe(email, "Beispielverein abgelaufen"), "198.51.100.72", token);

        assertThat(ergebnis.gespeichert()).isTrue();
        assertThat(ergebnis.einladungUngueltig()).isTrue();
        assertThat(jdbc.queryForObject(
                "select eingeladen_von_sponsor_org_id from pilot_anfrage where email = ?", UUID.class, email))
                .isNull();
        assertThat(jdbc.queryForObject("select email from pilot_einladung", String.class)).isNull();
        assertThat(jdbc.queryForObject("select token_hash from pilot_einladung", String.class)).isNull();
        assertThat(jdbc.queryForObject("select status from pilot_einladung", String.class)).isEqualTo("ABGELAUFEN");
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
        verify(mailVersand).sende(eq(email), any(MailNachricht.class));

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
    void zusageMitGleichemOrganisationsnamenAnAndererPlzLegtOrganisationMitEigenemSlugAn() {
        String kennung = UUID.randomUUID().toString();
        String name = "Doppelverein " + kennung;
        Organisation bestehend = new Organisation();
        bestehend.setName(name);
        bestehend.setSlug("doppelverein-" + kennung);
        bestehend.setTyp(OrgTyp.VEREIN);
        bestehend.setBranche(ch.sponsorplatz.organisation.Branche.SPORT);
        bestehend.setPostleitzahl("9000");
        bestehend.setStatus(OrgStatus.VERIFIED);
        Organisation gespeicherterVerein = organisationRepository.saveAndFlush(bestehend);
        UUID anfrageId = neuePilotAnfrage(name, "doppelverein-" + kennung + "@example.test");
        UUID adminId = neuerAdmin();
        when(regionService.istFreigeschaltet(
                ch.sponsorplatz.region.domain.Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(true);

        assertThat(verwaltungService.sageZu(anfrageId, adminId, false))
                .isEqualTo(PilotAnfrageZusageErgebnis.ZUGESAGT);

        UUID neueOrganisationId = jdbc.queryForObject(
                "select organisation_id from pilot_anfrage where id = ?", UUID.class, anfrageId);
        assertThat(neueOrganisationId).isNotEqualTo(gespeicherterVerein.getId());
        assertThat(jdbc.queryForObject(
                "select slug from organisation where id = ?", String.class, neueOrganisationId))
                .isEqualTo(gespeicherterVerein.getSlug() + "-1");
        assertThat(jdbc.queryForObject(
                "select rolle from einladung where org_id = ? and email = ?",
                String.class, neueOrganisationId, "doppelverein-" + kennung + "@example.test"))
                .isEqualTo(Rolle.ORG_OWNER.name());
    }

    @Test
    void zusageMitGleichemNamenUndGleicherPlzBrauchtBestaetigungUndLegtDanachEigeneOrganisationAn() {
        String kennung = UUID.randomUUID().toString();
        String name = "Doppelverein " + kennung;
        Organisation bestehend = new Organisation();
        bestehend.setName(name.toUpperCase(java.util.Locale.ROOT));
        bestehend.setSlug("doppelverein-" + kennung);
        bestehend.setTyp(OrgTyp.VEREIN);
        bestehend.setBranche(ch.sponsorplatz.organisation.Branche.SPORT);
        bestehend.setPostleitzahl("8000");
        bestehend.setStatus(OrgStatus.VERIFIED);
        Organisation gespeicherterVerein = organisationRepository.saveAndFlush(bestehend);
        String email = "doppelverein-" + kennung + "@example.test";
        UUID anfrageId = neuePilotAnfrage(name, email);
        UUID adminId = neuerAdmin();
        when(regionService.istFreigeschaltet(
                ch.sponsorplatz.region.domain.Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(true);

        assertThat(verwaltungService.sageZu(anfrageId, adminId, false, false))
                .isEqualTo(PilotAnfrageZusageErgebnis.GLEICHE_ORGANISATION_BESTAETIGEN);
        assertThat(jdbc.queryForObject(
                "select status from pilot_anfrage where id = ?", String.class, anfrageId))
                .isEqualTo(PilotAnfrageStatus.NEU.name());
        assertThat(jdbc.queryForObject(
                "select count(*) from pilot_anfrage where id = ? and organisation_id is not null",
                Integer.class, anfrageId)).isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from einladung where org_id = ? and email = ?",
                Integer.class, gespeicherterVerein.getId(), email)).isZero();
        verifyNoInteractions(mailVersand);

        assertThat(verwaltungService.findeAlle(adminId, null).stream()
                .filter(view -> view.id().equals(anfrageId))
                .findFirst()
                .orElseThrow()
                .bestehendeOrganisationName()).isEqualTo(name.toUpperCase(java.util.Locale.ROOT));

        assertThat(verwaltungService.sageZu(anfrageId, adminId, false, true))
                .isEqualTo(PilotAnfrageZusageErgebnis.ZUGESAGT);

        UUID neueOrganisationId = jdbc.queryForObject(
                "select organisation_id from pilot_anfrage where id = ?", UUID.class, anfrageId);
        assertThat(neueOrganisationId).isNotEqualTo(gespeicherterVerein.getId());
        assertThat(jdbc.queryForObject(
                "select slug from organisation where id = ?", String.class, neueOrganisationId))
                .isEqualTo(gespeicherterVerein.getSlug() + "-1");
        assertThat(jdbc.queryForObject(
                "select rolle from einladung where org_id = ? and email = ?",
                String.class, neueOrganisationId, email)).isEqualTo(Rolle.ORG_OWNER.name());
        verify(mailVersand).sende(eq(email), any(MailNachricht.class));
    }

    @Test
    void zusageMitGleichemAgenturnamenUndGleicherPlzBrauchtBestaetigung() {
        String kennung = UUID.randomUUID().toString();
        String name = "Doppelagentur " + kennung;
        Organisation bestehend = new Organisation();
        bestehend.setName(name.toUpperCase(java.util.Locale.ROOT));
        bestehend.setSlug("doppelagentur-" + kennung);
        bestehend.setTyp(OrgTyp.UNTERNEHMEN);
        bestehend.setSponsorBranche(SponsorBranche.ANDERE);
        bestehend.setPostleitzahl("8000");
        bestehend.setStatus(OrgStatus.VERIFIED);
        Organisation gespeicherteOrganisation = organisationRepository.saveAndFlush(bestehend);
        UUID anfrageId = neuePilotSponsorAnfrage(
                name, "doppelagentur-" + kennung + "@example.test", "8000");
        UUID adminId = neuerAdmin();
        when(regionService.istFreigeschaltet(
                ch.sponsorplatz.region.domain.Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(true);

        assertThat(verwaltungService.sageZu(anfrageId, adminId, false))
                .isEqualTo(PilotAnfrageZusageErgebnis.GLEICHE_ORGANISATION_BESTAETIGEN);
        assertThat(jdbc.queryForObject(
                "select status from pilot_anfrage where id = ?", String.class, anfrageId))
                .isEqualTo(PilotAnfrageStatus.NEU.name());
        assertThat(jdbc.queryForObject(
                "select organisation_id from pilot_anfrage where id = ?", UUID.class, anfrageId)).isNull();
        assertThat(jdbc.queryForObject(
                "select count(*) from organisation where lower(name) = lower(?) and postleitzahl = ?",
                Integer.class, name, "8000")).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select count(*) from einladung where email = ?", Integer.class,
                "doppelagentur-" + kennung + "@example.test")).isZero();
        verifyNoInteractions(mailVersand);

        assertThat(verwaltungService.sageZu(anfrageId, adminId, false, true))
                .isEqualTo(PilotAnfrageZusageErgebnis.ZUGESAGT);
        UUID neueOrganisationId = jdbc.queryForObject(
                "select organisation_id from pilot_anfrage where id = ?", UUID.class, anfrageId);
        assertThat(neueOrganisationId).isNotEqualTo(gespeicherteOrganisation.getId());
        assertThat(jdbc.queryForObject(
                "select slug from organisation where id = ?", String.class, neueOrganisationId))
                .isEqualTo(gespeicherteOrganisation.getSlug() + "-1");
        assertThat(jdbc.queryForObject(
                "select rolle from einladung where org_id = ? and email = ?",
                String.class, neueOrganisationId, "doppelagentur-" + kennung + "@example.test"))
                .isEqualTo(Rolle.ORG_OWNER.name());
        verify(mailVersand).sende(
                eq("doppelagentur-" + kennung + "@example.test"), any(MailNachricht.class));
    }

    @Test
    void zusageMitGleichemAgenturnamenAnAndererPlzLegtOrganisationMitEigenemSlugAn() {
        String kennung = UUID.randomUUID().toString();
        String name = "Doppelagentur " + kennung;
        Organisation bestehend = new Organisation();
        bestehend.setName(name);
        bestehend.setSlug("doppelagentur-" + kennung);
        bestehend.setTyp(OrgTyp.UNTERNEHMEN);
        bestehend.setSponsorBranche(SponsorBranche.ANDERE);
        bestehend.setPostleitzahl("9000");
        bestehend.setStatus(OrgStatus.VERIFIED);
        Organisation gespeicherteOrganisation = organisationRepository.saveAndFlush(bestehend);
        String email = "doppelagentur-" + kennung + "@example.test";
        UUID anfrageId = neuePilotSponsorAnfrage(name, email, "8000");
        UUID adminId = neuerAdmin();
        when(regionService.istFreigeschaltet(
                ch.sponsorplatz.region.domain.Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(true);

        assertThat(verwaltungService.sageZu(anfrageId, adminId, false))
                .isEqualTo(PilotAnfrageZusageErgebnis.ZUGESAGT);

        UUID neueOrganisationId = jdbc.queryForObject(
                "select organisation_id from pilot_anfrage where id = ?", UUID.class, anfrageId);
        assertThat(neueOrganisationId).isNotEqualTo(gespeicherteOrganisation.getId());
        assertThat(jdbc.queryForObject(
                "select typ from organisation where id = ?", String.class, neueOrganisationId))
                .isEqualTo(OrgTyp.UNTERNEHMEN.name());
        assertThat(jdbc.queryForObject(
                "select slug from organisation where id = ?", String.class, neueOrganisationId))
                .isEqualTo(gespeicherteOrganisation.getSlug() + "-1");
        assertThat(jdbc.queryForObject(
                "select rolle from einladung where org_id = ? and email = ?",
                String.class, neueOrganisationId, email)).isEqualTo(Rolle.ORG_OWNER.name());
        verify(mailVersand).sende(eq(email), any(MailNachricht.class));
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
        verify(mailVersand).sende(eq(email), any(MailNachricht.class));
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

    @Test
    void zweiteZusageAnMarkeMitOffenerEigentuemereinladungWirdAbgelehnt() {
        UUID adminId = neuerAdmin();
        UUID markeId = neueMarke("Marke mit offener Einladung " + UUID.randomUUID(), true);
        String markenName = jdbc.queryForObject(
                "select name from organisation where id = ?", String.class, markeId);
        UUID ersteAnfrage = neueMarkenAnfrage(markenName, "erste-" + UUID.randomUUID() + "@example.test");
        UUID zweiteAnfrage = neueMarkenAnfrage(markenName, "zweite-" + UUID.randomUUID() + "@example.test");
        when(regionService.istFreigeschaltet(
                ch.sponsorplatz.region.domain.Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(true);

        assertThat(verwaltungService.sageZu(ersteAnfrage, adminId, true))
                .isEqualTo(PilotAnfrageZusageErgebnis.ZUGESAGT);
        assertThat(verwaltungService.sageZu(zweiteAnfrage, adminId, true))
                .isEqualTo(PilotAnfrageZusageErgebnis.MARKE_HAT_OFFENE_EINLADUNGEN);

        assertThat(jdbc.queryForObject(
                "select status from pilot_anfrage where id = ?", String.class, zweiteAnfrage))
                .isEqualTo(PilotAnfrageStatus.NEU.name());
        assertThat(jdbc.queryForObject(
                "select count(*) from einladung where org_id = ? and rolle = 'ORG_OWNER'", Integer.class, markeId))
                .isEqualTo(1);
        var verwaltungsansicht = verwaltungService.findeAlle(adminId, null).stream()
                .filter(view -> view.id().equals(zweiteAnfrage))
                .findFirst()
                .orElseThrow();
        assertThat(verwaltungsansicht.bestehendeMarkeHatOffeneEinladungen()).isTrue();
    }

    @Test
    void nachAblaufDerErstenEigentuemereinladungKannDieNaechsteZusageErfolgen() {
        UUID adminId = neuerAdmin();
        UUID markeId = neueMarke("Marke mit abgelaufener Einladung " + UUID.randomUUID(), true);
        String markenName = jdbc.queryForObject(
                "select name from organisation where id = ?", String.class, markeId);
        UUID ersteAnfrage = neueMarkenAnfrage(markenName, "abgelaufen-" + UUID.randomUUID() + "@example.test");
        UUID zweiteAnfrage = neueMarkenAnfrage(markenName, "danach-" + UUID.randomUUID() + "@example.test");
        when(regionService.istFreigeschaltet(
                ch.sponsorplatz.region.domain.Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(true);

        assertThat(verwaltungService.sageZu(ersteAnfrage, adminId, true))
                .isEqualTo(PilotAnfrageZusageErgebnis.ZUGESAGT);
        assertThat(jdbc.update("update einladung set gueltig_bis = ? where org_id = ?",
                LocalDateTime.ofInstant(START.minusSeconds(1), ZoneOffset.UTC), markeId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select gueltig_bis from einladung where org_id = ?", LocalDateTime.class, markeId))
                .isBefore(LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC));
        assertThat(verwaltungService.sageZu(zweiteAnfrage, adminId, true))
                .isEqualTo(PilotAnfrageZusageErgebnis.ZUGESAGT);
        assertThat(jdbc.queryForObject(
                "select count(*) from einladung where org_id = ? and rolle = 'ORG_OWNER'", Integer.class, markeId))
                .isEqualTo(2);
    }

    @Test
    void nachRueckzugDerErstenEigentuemereinladungKannDieNaechsteZusageErfolgen() {
        UUID adminId = neuerAdmin();
        UUID markeId = neueMarke("Marke nach zurückgezogener Einladung " + UUID.randomUUID(), true);
        String markenName = jdbc.queryForObject(
                "select name from organisation where id = ?", String.class, markeId);
        UUID ersteAnfrage = neueMarkenAnfrage(markenName, "zurueckgezogen-" + UUID.randomUUID() + "@example.test");
        UUID zweiteAnfrage = neueMarkenAnfrage(markenName, "danach-" + UUID.randomUUID() + "@example.test");
        when(regionService.istFreigeschaltet(
                ch.sponsorplatz.region.domain.Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(true);

        assertThat(verwaltungService.sageZu(ersteAnfrage, adminId, true))
                .isEqualTo(PilotAnfrageZusageErgebnis.ZUGESAGT);
        jdbc.update("delete from einladung where org_id = ?", markeId);

        assertThat(verwaltungService.sageZu(zweiteAnfrage, adminId, true))
                .isEqualTo(PilotAnfrageZusageErgebnis.ZUGESAGT);
        assertThat(jdbc.queryForObject(
                "select count(*) from einladung where org_id = ? and rolle = 'ORG_OWNER'", Integer.class, markeId))
                .isEqualTo(1);
    }

    @Test
    void paralleleZusageAnDieselbeLeereMarkeErzeugtNurEineEigentuemereinladung() throws Exception {
        UUID adminId = neuerAdmin();
        UUID markeId = neueMarke("Parallele Marke " + UUID.randomUUID(), true);
        String markenName = jdbc.queryForObject(
                "select name from organisation where id = ?", String.class, markeId);
        UUID ersteAnfrage = neueMarkenAnfrage(markenName, "parallel-1-" + UUID.randomUUID() + "@example.test");
        UUID zweiteAnfrage = neueMarkenAnfrage(markenName, "parallel-2-" + UUID.randomUUID() + "@example.test");
        when(regionService.istFreigeschaltet(
                ch.sponsorplatz.region.domain.Stufe.ANGEBOT_UND_VORTEILE, "8000")).thenReturn(true);
        CountDownLatch start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var ersteZusage = executor.submit(() -> {
                start.await();
                return verwaltungService.sageZu(ersteAnfrage, adminId, true);
            });
            var zweiteZusage = executor.submit(() -> {
                start.await();
                return verwaltungService.sageZu(zweiteAnfrage, adminId, true);
            });
            start.countDown();

            assertThat(List.of(
                    ersteZusage.get(30, TimeUnit.SECONDS),
                    zweiteZusage.get(30, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(
                            PilotAnfrageZusageErgebnis.ZUGESAGT,
                            PilotAnfrageZusageErgebnis.MARKE_HAT_OFFENE_EINLADUNGEN);
        }

        assertThat(jdbc.queryForObject(
                "select count(*) from einladung where org_id = ? and rolle = 'ORG_OWNER'", Integer.class, markeId))
                .isEqualTo(1);
    }

    private PilotAnfrageEingabe eingabe(String email, String organisationsName) {
        return new PilotAnfrageEingabe(
                PilotAnfrageRolle.VEREIN, organisationsName, PilotAnfrageBereich.BALLSPORT, null,
                "8000", "Beispielort", "Beispiel", "Kontakt", email,
                "", "", "", "", "", "", "", "", "", "", "", false);
    }

    private PilotAnfrageEingabe eingabeMitProbepaket(String email, String organisationsName) {
        return new PilotAnfrageEingabe(
                PilotAnfrageRolle.VEREIN, organisationsName, PilotAnfrageBereich.BALLSPORT, null,
                "8000", "Beispielort", "Beispiel", "Kontakt", email,
                "Beispielpaket", "stand, trikot", "", "", "", "", "", "", "", "", "", false);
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

    private UUID neuePilotSponsorAnfrage(String name, String email, String plz) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into pilot_anfrage
                    (id, rolle, organisations_name, sponsor_art, plz, ort, vorname, nachname, email,
                     updates, status, eingereicht_am, aktualisiert_am)
                values (?, 'SPONSOR', ?, 'AGENTUR', ?, 'Beispielort', 'Beispiel', 'Kontakt',
                        ?, false, 'NEU', ?, ?)
                """, id, name, plz, email, Timestamp.from(START), Timestamp.from(START));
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

    private TestSponsor neuerSponsor() {
        AppUser sponsor = new AppUser();
        sponsor.setEmail("sponsor-" + UUID.randomUUID() + "@example.test");
        sponsor.setAnzeigename("Beispielsponsor");
        sponsor.setPasswortHash("test-hash");
        sponsor = appUserRepository.saveAndFlush(sponsor);

        Organisation organisation = new Organisation();
        organisation.setName("Beispielsponsor");
        organisation.setSlug("beispielsponsor-" + UUID.randomUUID());
        organisation.setTyp(OrgTyp.UNTERNEHMEN);
        organisation.setSponsorBranche(SponsorBranche.VERSICHERUNG);
        organisation.setStatus(OrgStatus.VERIFIED);
        organisation = organisationRepository.saveAndFlush(organisation);
        mitgliedschaftService.fuegeHinzu(
                organisation.getId(), sponsor.getId(), Rolle.ORG_EDITOR, null);
        return new TestSponsor(organisation.getId(), sponsor.getEmail());
    }

    private record TestSponsor(UUID id, String email) {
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
