package ch.sponsorplatz.vorteilsseite.adapter.out.persistenz;

import ch.sponsorplatz.lead.application.LeadFunktionPort;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteAblage;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungsBenachrichtigungPort;
import ch.sponsorplatz.vorteilsseite.domain.Kurzlink;
import ch.sponsorplatz.vorteilsseite.domain.Vorteil;
import ch.sponsorplatz.vorteilsseite.domain.VorteilArt;
import ch.sponsorplatz.vorteilsseite.domain.VorteilZielgruppe;
import ch.sponsorplatz.vorteilsseite.domain.Vorteilsseite;
import ch.sponsorplatz.vorteilsseite.domain.VorteilsseiteStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("prod")
@TestPropertySource(properties = "sponsorplatz.funktion.kontakte=false")
class VorteilsseiteBeratungSchalterAusPostgresIT {

    private static final String KURZLINK = "abc2388c";

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "vorteil_beratung_aus");
    }

    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mockMvc;
    @Autowired private VorteilsseiteAblage ablage;
    @Autowired private VorteilsseiteBeratungService beratung;
    @Autowired private LeadFunktionPort funktion;
    @MockitoBean private VorteilsseiteBeratungsBenachrichtigungPort benachrichtigung;

    private UUID seiteId;
    private UUID vereinId;
    private UUID partnerId;

    @AfterEach
    void bereinigeDaten() {
        if (seiteId != null) {
            List<UUID> einwilligungsIds = jdbc.queryForList(
                    "select einwilligung_id from lead where bezug_art = 'VORTEILSSEITE' and bezug_id = ?",
                    UUID.class, seiteId);
            jdbc.update("delete from lead where bezug_art = 'VORTEILSSEITE' and bezug_id = ?", seiteId);
            einwilligungsIds.forEach(id -> jdbc.update("delete from einwilligung where id = ?", id));
            jdbc.update("delete from formular_drosselung where formular = 'BERATUNG'");
            jdbc.update("delete from audit_log where ziel_id = ?", seiteId);
            jdbc.update("delete from reichweite_tag where vorteilsseite_id = ?", seiteId);
            jdbc.update("delete from vorteil where vorteilsseite_id = ?", seiteId);
            jdbc.update("delete from vorteilsseite where id = ?", seiteId);
        }
        if (vereinId != null) {
            jdbc.update("delete from organisation where id = ?", vereinId);
        }
        if (partnerId != null) {
            jdbc.update("delete from organisation where id = ?", partnerId);
        }
    }

    @Test
    void ausgeschalteteBeratungIstInDerProduktionsketteMitPostgresNichtErreichbar() throws Exception {
        assertThat(funktion.istAktiv()).isFalse();
        Vorteilsseite seite = neueFreigegebeneSeite();
        ablage.speichere(seite);
        String kennung = beratung.findeEinwilligungsAnzeige(
                        KURZLINK, Locale.forLanguageTag("de-CH"))
                .orElseThrow()
                .kennung();

        mockMvc.perform(post("/v/{kurzlink}/beratung", KURZLINK)
                        .param("vorname", "Beispiel")
                        .param("nachname", "Kontakt")
                        .param("email", "kontakt@example.test")
                        .param("einwilligung", "true")
                        .param("einwilligungsKennung", kennung)
                        .with(csrf()))
                .andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject(
                "select count(*) from lead where bezug_art = 'VORTEILSSEITE' and bezug_id = ?",
                Integer.class, seiteId)).isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from reichweite_tag where vorteilsseite_id = ? and art = 'BERATUNGSANFRAGE'",
                Integer.class, seiteId)).isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from formular_drosselung where formular = 'BERATUNG'",
                Integer.class)).isZero();
        verifyNoInteractions(benachrichtigung);
    }

    private Vorteilsseite neueFreigegebeneSeite() {
        vereinId = UUID.randomUUID();
        partnerId = UUID.randomUUID();
        seiteId = UUID.randomUUID();
        legeOrganisationAn(vereinId, "VEREIN", "Beispielverein", "verein-" + vereinId, "SPORT", null);
        legeOrganisationAn(partnerId, "UNTERNEHMEN", "Beispiel Partnerin", "partner-" + partnerId, null, "ANDERE");

        Instant freigabe = Instant.parse("2026-12-24T08:00:00Z");
        Vorteil vorteil = new Vorteil(
                UUID.randomUUID(), seiteId, VorteilArt.RAHMENVERTRAG, "Beispielvorteil",
                "Konditionen nur als Text.", VorteilZielgruppe.ALLE,
                "Hinweis bei der Partnerin", "Hinweis für anderswo", null, 0);
        return new Vorteilsseite(
                seiteId, vereinId, partnerId, new Kurzlink(KURZLINK), true,
                VorteilsseiteStatus.FREIGEGEBEN, freigabe, freigabe, "Schritte", List.of(vorteil));
    }

    private void legeOrganisationAn(
            UUID id, String typ, String name, String slug, String branche, String sponsorBranche) {
        jdbc.update("""
                insert into organisation (id, typ, name, slug, status, branche, sponsor_branche)
                values (?, ?, ?, ?, 'VERIFIED', ?, ?)
                """, id, typ, name, slug, branche, sponsorBranche);
    }
}
