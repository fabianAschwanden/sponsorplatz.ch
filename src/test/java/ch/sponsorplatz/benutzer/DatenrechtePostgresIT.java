package ch.sponsorplatz.benutzer;

import ch.sponsorplatz.audit.DatenExportService;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.OrganisationsLoeschauftragService;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.projekt.AssetTyp;
import ch.sponsorplatz.projekt.EntityTyp;
import ch.sponsorplatz.projekt.MedienAsset;
import ch.sponsorplatz.projekt.MedienAssetService;
import ch.sponsorplatz.benutzer.application.KontoLoeschungBestaetigungException;
import ch.sponsorplatz.benutzer.application.KontoLoeschungLetzteEigentuemerschaftException;
import ch.sponsorplatz.benutzer.oidc.SponsorplatzOidcUser;
import ch.sponsorplatz.benutzer.oidc.SponsorplatzOidcUserService;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;

import java.time.Instant;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

@SpringBootTest
@ActiveProfiles("prod")
@TestPropertySource(properties = {
        "sponsorplatz.funktion.zahlung=false",
        "sponsorplatz.funktion.vertrag=false",
        "sponsorplatz.funktion.rechnung=false",
        "sponsorplatz.funktion.aufgaben=false",
        "sponsorplatz.funktion.matching=false"
})
class DatenrechtePostgresIT {

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "datenrechte_postgres");
    }

    @Autowired private AppUserRepository benutzer;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private MitgliedschaftService mitgliedschaften;
    @Autowired private DatenExportService datenExport;
    @Autowired private OrganisationsLoeschauftragService organisationsLoeschung;
    @Autowired private KontoLoeschungService kontoLoeschung;
    @Autowired private PasswordEncoder passwortEncoder;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private SessionRegistry sessionRegistry;
    @Autowired private MedienAssetService medienAssetService;
    @Value("${sponsorplatz.storage.lokal.basis-pfad}")
    private String storageBasisPfad;

    @Test
    void exportiertEinKontoOhneWeitereDatenAlsGueltigesJson() throws Exception {
        AppUser user = neuerBenutzer();

        var export = datenExport.exportiere(user.getId());
        var json = objectMapper.readTree(objectMapper.writeValueAsBytes(export));

        assertThat(json.path("anfragen")).isEmpty();
        assertThat(json.path("nachrichten")).isEmpty();
        assertThat(json.path("einwilligungen")).isEmpty();
        assertThat(json.toString()).doesNotContain("passwortHash", "hash-fuer-tests");
    }

    @Test
    void loeschtPasswortkontoNachBestaetigungMitPasswort() {
        AppUser user = neuerBenutzer();
        user.setPasswortHash(passwortEncoder.encode("passwort-fuer-tests"));
        benutzer.saveAndFlush(user);

        kontoLoeschung.loescheKonto(user.getId(), "passwort-fuer-tests", null);

        AppUser geloescht = benutzer.findById(user.getId()).orElseThrow();
        assertThat(geloescht.isAktiv()).isFalse();
        assertThat(geloescht.getAnzeigename()).isEqualTo("Gelöschte Person");
    }

    @Test
    void loeschtOidcOnlyKontoNachBestaetigungMitEmailOhneGrossKleinschreibung() {
        AppUser user = neuerBenutzer();
        user.setPasswortHash(SponsorplatzOidcUserService.OIDC_ONLY_PASSWORT_MARKER);
        benutzer.saveAndFlush(user);

        kontoLoeschung.loescheKonto(user.getId(), null, user.getEmail().toUpperCase(java.util.Locale.ROOT));

        assertThat(benutzer.findById(user.getId()).orElseThrow().isAktiv()).isFalse();
    }

    @Test
    void beendetOidcSitzungAuchWennProviderAdresseVonKontoadresseAbweicht() {
        AppUser user = neuerBenutzer();
        user.setPasswortHash(SponsorplatzOidcUserService.OIDC_ONLY_PASSWORT_MARKER);
        benutzer.saveAndFlush(user);
        String sitzungsId = "oidc-" + UUID.randomUUID();
        Instant jetzt = Instant.now();
        OidcIdToken token = new OidcIdToken("test-id-token", jetzt, jetzt.plusSeconds(300),
                Map.of("iss", "https://issuer.example", "sub", "test-subject",
                        "aud", List.of("test-client"), "iat", jetzt.getEpochSecond(),
                        "exp", jetzt.plusSeconds(300).getEpochSecond(),
                        "email", "anbieteradresse@example.ch"));
        DefaultOidcUser providerUser = new DefaultOidcUser(
                List.of(new SimpleGrantedAuthority("ROLE_USER")), token, "sub");
        SponsorplatzOidcUser principal = new SponsorplatzOidcUser(
                providerUser.getAuthorities(), providerUser, user.getEmail());
        sessionRegistry.registerNewSession(sitzungsId, principal);

        kontoLoeschung.loescheKonto(user.getId(), null, user.getEmail());

        assertThat(sessionRegistry.getSessionInformation(sitzungsId).isExpired()).isTrue();
        sessionRegistry.removeSessionInformation(sitzungsId);
    }

    @Test
    void profilbildLoeschfehlerVerhindertPseudonymisierungUndSitzungsendeNicht() throws IOException {
        AppUser user = neuerBenutzer();
        user.setPasswortHash(passwortEncoder.encode("passwort-fuer-tests"));
        benutzer.saveAndFlush(user);
        MedienAsset profilbild = medienAssetService.speichereBytes(
                new byte[] {1, 2, 3}, "profil.png", "image/png",
                EntityTyp.USER, user.getId(), AssetTyp.PROFILBILD);
        user.setProfilbildId(profilbild.getId());
        benutzer.saveAndFlush(user);
        String sitzungsId = "profilbild-" + UUID.randomUUID();
        sessionRegistry.registerNewSession(sitzungsId,
                org.springframework.security.core.userdetails.User.withUsername(user.getEmail())
                        .password("nicht-verwendet")
                        .roles("USER")
                        .build());
        Path datei = Path.of(storageBasisPfad, profilbild.getStoragePfad());
        Files.delete(datei);
        Files.createDirectory(datei);
        Path marker = datei.resolve("wird-nicht-geloescht");
        Files.writeString(marker, "Testdatei");

        try {
            kontoLoeschung.loescheKonto(user.getId(), "passwort-fuer-tests", null);

            AppUser geloescht = benutzer.findById(user.getId()).orElseThrow();
            assertThat(geloescht.isAktiv()).isFalse();
            assertThat(geloescht.getAnzeigename()).isEqualTo("Gelöschte Person");
            assertThat(geloescht.getProfilbildId()).isNull();
            assertThat(medienAssetService.findeNachId(profilbild.getId())).isEmpty();
            assertThat(sessionRegistry.getSessionInformation(sitzungsId).isExpired()).isTrue();
            assertThat(Files.exists(marker)).isTrue();
        } finally {
            Files.deleteIfExists(marker);
            Files.deleteIfExists(datei);
            sessionRegistry.removeSessionInformation(sitzungsId);
        }
    }

    @Test
    void oidcOnlyKontoLehntFalscheEmailBestaetigungAb() {
        AppUser user = neuerBenutzer();
        user.setPasswortHash(SponsorplatzOidcUserService.OIDC_ONLY_PASSWORT_MARKER);
        benutzer.saveAndFlush(user);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> kontoLoeschung.loescheKonto(user.getId(), null, "falsch@e2e.test"))
                .isInstanceOf(KontoLoeschungBestaetigungException.class);
        assertThat(benutzer.findById(user.getId()).orElseThrow().isAktiv()).isTrue();
    }

    @Test
    void letzteEigentuemerschaftLehntLoeschungMitOrganisationshinweisAb() {
        AppUser owner = neuerBenutzer();
        owner.setPasswortHash(passwortEncoder.encode("passwort-fuer-tests"));
        benutzer.saveAndFlush(owner);
        Organisation verein = neueOrganisation();
        mitgliedschaften.fuegeHinzu(verein.getId(), owner.getId(), Rolle.ORG_OWNER, null);

        KontoLoeschungLetzteEigentuemerschaftException ausnahme = catchThrowableOfType(
                () -> kontoLoeschung.loescheKonto(owner.getId(), "passwort-fuer-tests", null),
                KontoLoeschungLetzteEigentuemerschaftException.class);

        assertThat(ausnahme.organisationen()).containsExactly(
                new KontoLoeschungLetzteEigentuemerschaftException.OrganisationHinweis(
                        verein.getName(), verein.getSlug()));
    }

    @Test
    void fuehrtOrganisationsloeschauftragMitErhaltDerPflichtbrancheAus() {
        AppUser owner = neuerBenutzer();
        Organisation verein = neueOrganisation();
        mitgliedschaften.fuegeHinzu(verein.getId(), owner.getId(), Rolle.ORG_OWNER, null);

        organisationsLoeschung.fordereAn(verein.getSlug(), owner.getId());
        var auftrag = organisationsLoeschung.offeneAuftraege().stream()
                .filter(eintrag -> eintrag.organisationId().equals(verein.getId()))
                .findFirst()
                .orElseThrow();
        organisationsLoeschung.fuehreAus(auftrag.id());

        Organisation anonymisiert = organisationen.findById(verein.getId()).orElseThrow();
        assertThat(anonymisiert.getName()).isEqualTo("Gelöschte Organisation");
        assertThat(anonymisiert.getBranche()).isEqualTo(Branche.SPORT);
        assertThat(jdbc.queryForObject(
                "select status from organisations_loeschauftrag where id = ?",
                String.class, auftrag.id())).isEqualTo("AUSGEFUEHRT");
    }

    private AppUser neuerBenutzer() {
        AppUser user = new AppUser();
        user.setEmail("datenrechte-" + UUID.randomUUID() + "@e2e.test");
        user.setPasswortHash("hash-fuer-tests");
        user.setAnzeigename("Beispiel Person");
        user.setEmailVerifiziert(true);
        return benutzer.saveAndFlush(user);
    }

    private Organisation neueOrganisation() {
        Organisation organisation = new Organisation();
        organisation.setName("Beispiel Verein");
        organisation.setSlug("datenrechte-" + UUID.randomUUID());
        organisation.setTyp(OrgTyp.VEREIN);
        organisation.setBranche(Branche.SPORT);
        organisation.setStatus(OrgStatus.VERIFIED);
        organisation.setBeispiel(true);
        return organisationen.saveAndFlush(organisation);
    }
}
