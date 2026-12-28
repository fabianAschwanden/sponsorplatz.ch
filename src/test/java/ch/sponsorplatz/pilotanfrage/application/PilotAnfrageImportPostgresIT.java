package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.pilotanfrage.adapter.in.web.PilotAnfrageImportParser;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import ch.sponsorplatz.shared.mail.MailVersand;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("prod")
class PilotAnfrageImportPostgresIT {

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "pilot_anfrage_import_postgres");
    }

    @Autowired private PilotAnfrageImportService importService;
    @Autowired private PilotAnfrageImportParser parser;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AppUserRepository benutzer;
    @Autowired private JdbcTemplate jdbc;
    @MockitoBean private MailVersand mailVersand;

    private UUID adminId;
    private byte[] json;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("delete from pilot_anfrage");
        jdbc.update("delete from einwilligung where bezug_art = 'PILOT_ANFRAGE'");
        jdbc.update("delete from audit_log where aktion = 'PILOT_ANFRAGEN_IMPORTIERT'");

        AppUser admin = new AppUser();
        admin.setEmail("pilot-import-" + UUID.randomUUID() + "@example.org");
        admin.setAnzeigename("Beispiel Admin");
        admin.setPasswortHash("test-hash");
        admin.setPlatformRolle(PlatformRolle.PLATFORM_ADMIN);
        admin.setEmailVerifiziert(true);
        adminId = benutzer.saveAndFlush(admin).getId();

        json = beispielDatei();
    }

    @Test
    void importiertDreiZeilenMitEinwilligungHerkunftUndStatusUndIstWiederholbar() {
        PilotAnfrageImportDatei datei = parser.parse(json);
        PilotAnfrageImportVorschau vorschau = importService.pruefe(adminId, datei);

        assertThat(vorschau.neu()).isEqualTo(3);
        assertThat(vorschau.bereitsVorhanden()).isZero();
        assertThat(vorschau.quellstatusAbweichend()).isEqualTo(1);
        assertThat(vorschau.ohnePlz()).isEqualTo(1);

        PilotAnfrageImportErgebnis ergebnis = importService.uebernehme(adminId, datei, false);

        assertThat(ergebnis.uebernommen()).isEqualTo(3);
        assertThat(jdbc.queryForObject("select count(*) from pilot_anfrage", Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForObject(
                "select count(*) from einwilligung where bezug_art = 'PILOT_ANFRAGE'",
                Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForObject(
                "select gegenleistungen from pilot_anfrage where herkunft_id = '1001'",
                String.class)).isEqualTo("Stand am Anlass, Website-Logo");
        assertThat(jdbc.queryForObject(
                "select programme from pilot_anfrage where herkunft_id = '1002'",
                String.class)).isEqualTo("Programm A, Programm B");
        assertThat(jdbc.queryForObject(
                "select plz from pilot_anfrage where herkunft_id = '1003'",
                String.class)).isEmpty();
        assertThat(jdbc.queryForObject(
                "select status from pilot_anfrage where herkunft_id = '1002'",
                String.class)).isEqualTo("NEU");
        assertThat(jdbc.queryForObject(
                "select herkunft from pilot_anfrage where herkunft_id = '1001'",
                String.class)).isEqualTo("HOSTPOINT");
        assertThat(jdbc.queryForObject(
                "select count(*) from einwilligung e join pilot_anfrage p on p.einwilligung_id = e.id "
                        + "where p.herkunft_id = '1001' and e.zweck = 'PILOT_ANFRAGE' "
                        + "and e.wortlaut = 'Beispielwortlaut 1001'",
                Integer.class)).isEqualTo(1);

        PilotAnfrageImportVorschau zweiteVorschau = importService.pruefe(adminId, datei);
        assertThat(zweiteVorschau.neu()).isZero();
        assertThat(zweiteVorschau.bereitsVorhanden()).isEqualTo(3);
        assertThat(importService.uebernehme(adminId, datei, false).uebernommen()).isZero();
        assertThat(jdbc.queryForObject("select count(*) from pilot_anfrage", Integer.class)).isEqualTo(3);

        String details = jdbc.queryForObject(
                "select details from audit_log where aktion = 'PILOT_ANFRAGEN_IMPORTIERT' "
                        + "and benutzer_id = ? and details like '%uebernommen=3%' limit 1",
                String.class, adminId);
        assertThat(details).contains("uebernommen=3", "1001", "1002", "1003")
                .doesNotContain("example.org", "Beispielverein");
        verifyNoInteractions(mailVersand);
    }

    @Test
    void fehlerzeileVerhindertUebernahmeBisAuslassenAusdruecklichGewaehltWird() throws Exception {
        Map<String, Object> fehlerzeile = zeile("2002", "unbekannt", "Beispielorganisation");
        Map<String, Object> gueltigeZeile = zeile("2001", "verein", "Beispielverein Fehler");
        gueltigeZeile.put("daten", objectMapper.writeValueAsString(
                Map.of("organisation", Map.of("bereich", "BALLSPORT"))));
        byte[] dateiInhalt = objectMapper.writeValueAsBytes(List.of(gueltigeZeile, fehlerzeile));
        PilotAnfrageImportDatei datei = parser.parse(dateiInhalt);
        assertThat(importService.pruefe(adminId, datei).fehler()).isEqualTo(1);

        assertThatThrownBy(() -> importService.uebernehme(adminId, datei, false))
                .isInstanceOf(PilotAnfrageImportFehlerzeilenException.class);
        assertThat(jdbc.queryForObject("select count(*) from pilot_anfrage", Integer.class)).isZero();

        assertThat(importService.uebernehme(adminId, datei, true).uebernommen()).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from pilot_anfrage", Integer.class)).isEqualTo(1);
        verifyNoInteractions(mailVersand);
    }

    private byte[] beispielDatei() throws Exception {
        Map<String, Object> verein = zeile("1001", "verein", "Beispielverein Import");
        verein.put("plz", "8000");
        verein.put("updates", "1");
        verein.put("daten", objectMapper.writeValueAsString(Map.of(
                "organisation", Map.of("bereich", "BALLSPORT"),
                "angebot", Map.of(
                        "paketname", "Beispielpaket",
                        "gegenleistungen", List.of(
                                Map.of("label", "Stand am Anlass"),
                                Map.of("label", "Website-Logo"))))));

        Map<String, Object> sponsor = zeile("1002", "sponsor", "Beispielpartner Import");
        sponsor.put("plz", "7000");
        sponsor.put("email", "partner-" + UUID.randomUUID() + "@example.org");
        sponsor.put("status", "angenommen");
        sponsor.put("updates", "false");
        Map<String, Object> interesse = Map.of(
                "themen", List.of("standaktionen", "newsletter"),
                "suche", "Vereine in der Region",
                "programme", List.of("Programm A", "Programm B"));
        sponsor.put("daten", objectMapper.writeValueAsString(Map.of(
                "organisation", Map.of("typ", "partner"),
                "interesse", interesse)));

        Map<String, Object> ohnePlz = zeile("1003", "verein", "Beispielverein ohne PLZ");
        ohnePlz.put("plz", "");
        ohnePlz.put("kontakt_name", "Einzelname");
        ohnePlz.put("email", "ohne-plz-" + UUID.randomUUID() + "@example.org");
        ohnePlz.put("daten", objectMapper.writeValueAsString(
                Map.of("organisation", Map.of("bereich", "ANDERES"))));
        return objectMapper.writeValueAsBytes(List.of(verein, sponsor, ohnePlz));
    }

    private Map<String, Object> zeile(String id, String rolle, String organisationsName) {
        return new java.util.LinkedHashMap<>(Map.ofEntries(
                Map.entry("id", id),
                Map.entry("erstellt_am", "2026-12-01 10:15:30"),
                Map.entry("rolle", rolle),
                Map.entry("organisation", organisationsName),
                Map.entry("ort", "Beispielort"),
                Map.entry("kontakt_name", "Beispiel Kontakt"),
                Map.entry("email", "pilot-" + id + "@example.org"),
                Map.entry("updates", "0"),
                Map.entry("einwilligung_am", "2026-12-01 10:16:00"),
                Map.entry("einwilligung_text", "Beispielwortlaut " + id),
                Map.entry("daten", "{}")));
    }
}
