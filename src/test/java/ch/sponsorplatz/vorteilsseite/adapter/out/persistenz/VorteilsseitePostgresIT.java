package ch.sponsorplatz.vorteilsseite.adapter.out.persistenz;

import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteAblage;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("prod")
class VorteilsseitePostgresIT {

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "vorteilsseite_postgres");
    }

    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mockMvc;
    @Autowired private VorteilsseiteAblage ablage;

    private final List<UUID> seitenIds = new ArrayList<>();
    private final List<UUID> organisationsIds = new ArrayList<>();

    @AfterEach
    void bereinigeDaten() {
        seitenIds.forEach(id -> {
            jdbc.update("delete from vorteil where vorteilsseite_id = ?", id);
            jdbc.update("delete from vorteilsseite where id = ?", id);
        });
        organisationsIds.forEach(id -> jdbc.update("delete from organisation where id = ?", id));
        seitenIds.clear();
        organisationsIds.clear();
    }

    @Test
    void speichertUndLiefertOeffentlicheSeiteMitBausteinen() throws Exception {
        Vorteilsseite seite = neueSeite("abc23456", VorteilsseiteStatus.FREIGEGEBEN);
        ablage.speichere(seite);

        assertThat(ablage.findeNachKurzlink(seite.kurzlink().wert()))
                .get()
                .satisfies(daten -> {
                    assertThat(daten.seite().vorteile()).hasSize(1);
                    assertThat(daten.seite().vorteile().getFirst().titel()).isEqualTo("Beispielvorteil");
                });
        mockMvc.perform(get("/v/{kurzlink}", seite.kurzlink().wert()))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"))
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .contains("Beispielverein", "Beispielvorteil", "Konditionen nur als Text."));
    }

    @Test
    void datenbankVerhindertDoppelteKurzlinks() {
        Vorteilsseite erste = neueSeite("def23456", VorteilsseiteStatus.ENTWURF);
        ablage.speichere(erste);
        Vorteilsseite zweite = new Vorteilsseite(
                UUID.randomUUID(), erste.vereinId(), erste.partnerId(), erste.kurzlink(),
                false, VorteilsseiteStatus.ENTWURF, null, null, null, List.of());
        seitenIds.add(zweite.id());

        assertThatThrownBy(() -> ablage.speichere(zweite))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void entwurfUndUnbekannterKurzlinkLiefernOeffentlich404() throws Exception {
        Vorteilsseite entwurf = neueSeite("ghj23456", VorteilsseiteStatus.ENTWURF);
        ablage.speichere(entwurf);

        mockMvc.perform(get("/v/{kurzlink}", entwurf.kurzlink().wert()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/v/unbekannt"))
                .andExpect(status().isNotFound());
    }

    private Vorteilsseite neueSeite(String kurzlink, VorteilsseiteStatus status) {
        UUID vereinId = UUID.randomUUID();
        UUID partnerId = UUID.randomUUID();
        UUID seiteId = UUID.randomUUID();
        organisationsIds.addAll(List.of(vereinId, partnerId));
        seitenIds.add(seiteId);
        legeOrganisationAn(vereinId, "VEREIN", "Beispielverein", "vorteilsseite-verein-" + vereinId,
                "SPORT", null);
        legeOrganisationAn(partnerId, "UNTERNEHMEN", "Muster Partnerin",
                "vorteilsseite-partner-" + partnerId, null, "ANDERE");
        Instant freigabe = status == VorteilsseiteStatus.FREIGEGEBEN
                ? Instant.parse("2026-12-24T08:00:00Z")
                : null;
        List<Vorteil> vorteile = List.of(new Vorteil(
                UUID.randomUUID(), seiteId, VorteilArt.RAHMENVERTRAG, "Beispielvorteil",
                "Konditionen nur als Text.", VorteilZielgruppe.ALLE,
                "Hinweis bei der Partnerin", "Hinweis für anderswo", null, 0));
        return new Vorteilsseite(
                seiteId, vereinId, partnerId, new Kurzlink(kurzlink), false,
                status, freigabe, freigabe, "Schritte", vorteile);
    }

    private void legeOrganisationAn(
            UUID id, String typ, String name, String slug, String branche, String sponsorBranche) {
        jdbc.update("""
                insert into organisation (id, typ, name, slug, status, branche, sponsor_branche)
                values (?, ?, ?, ?, 'VERIFIED', ?, ?)
                """, id, typ, name, slug, branche, sponsorBranche);
    }
}
