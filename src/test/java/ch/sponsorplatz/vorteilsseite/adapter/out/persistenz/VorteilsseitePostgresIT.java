package ch.sponsorplatz.vorteilsseite.adapter.out.persistenz;

import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteAblage;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteRechtePort;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteVerbindungPort;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteVorteilDaten;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteZugriffVerweigertException;
import ch.sponsorplatz.vorteilsseite.domain.Kurzlink;
import ch.sponsorplatz.vorteilsseite.domain.Vorteil;
import ch.sponsorplatz.vorteilsseite.domain.VorteilArt;
import ch.sponsorplatz.vorteilsseite.domain.VorteilZielgruppe;
import ch.sponsorplatz.vorteilsseite.domain.Vorteilsseite;
import ch.sponsorplatz.vorteilsseite.domain.VorteilsseiteStatus;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.text.PDFTextStripper;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
    @Autowired private VorteilsseiteService service;
    @Autowired private VorteilsseiteVerbindungPort verbindungen;
    @MockitoBean private VorteilsseiteRechtePort rechte;

    private final List<UUID> seitenIds = new ArrayList<>();
    private final List<UUID> organisationsIds = new ArrayList<>();
    private final List<UUID> anfrageIds = new ArrayList<>();
    private final List<UUID> benutzerIds = new ArrayList<>();

    @AfterEach
    void bereinigeDaten() {
        seitenIds.forEach(id -> {
            jdbc.update("delete from audit_log where ziel_id = ?", id);
            jdbc.update("delete from vorteil where vorteilsseite_id = ?", id);
            jdbc.update("delete from vorteilsseite where id = ?", id);
        });
        anfrageIds.forEach(id -> {
            jdbc.update("delete from vertrag where anfrage_id = ?", id);
            jdbc.update("delete from sponsoring_anfrage where id = ?", id);
        });
        benutzerIds.forEach(id -> jdbc.update("delete from app_user where id = ?", id));
        organisationsIds.forEach(id -> jdbc.update("delete from organisation where id = ?", id));
        seitenIds.clear();
        organisationsIds.clear();
        anfrageIds.clear();
        benutzerIds.clear();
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
    void datenbankErlaubtNurEineVorteilsseiteProVerein() {
        Vorteilsseite erste = neueSeite("abc2345d", VorteilsseiteStatus.ENTWURF);
        ablage.speichere(erste);
        Vorteilsseite zweite = new Vorteilsseite(
                UUID.randomUUID(), erste.vereinId(), erste.partnerId(), new Kurzlink("def2345d"),
                false, VorteilsseiteStatus.ENTWURF, null, null, null, List.of());
        seitenIds.add(zweite.id());

        assertThatThrownBy(() -> ablage.speichere(zweite))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void verbundeneVereineAusAngenommenerAnfrageFreigabenUndAuditLaufenInEinerTransaktion()
            throws Exception {
        UUID vereinId = UUID.randomUUID();
        UUID partnerId = UUID.randomUUID();
        UUID benutzerId = UUID.randomUUID();
        UUID anfrageId = UUID.randomUUID();
        organisationsIds.addAll(List.of(vereinId, partnerId));
        anfrageIds.add(anfrageId);
        legeOrganisationAn(vereinId, "VEREIN", "Beispielverein", "pflege-verein-" + vereinId,
                "SPORT", null);
        legeOrganisationAn(partnerId, "UNTERNEHMEN", "Beispiel Partnerin", "pflege-partner-" + partnerId,
                null, "ANDERE");
        legeAnfrageAn(anfrageId, partnerId, vereinId, "ANGENOMMEN");
        when(rechte.kannOrganisationBearbeiten(any())).thenReturn(true);

        assertThat(verbindungen.findeVerbundeneVereine(partnerId))
                .extracting(verein -> verein.id())
                .containsExactly(vereinId);
        assertThatThrownBy(() -> service.legeAn(
                "pflege-partner-" + partnerId, UUID.randomUUID(), benutzerId))
                .isInstanceOf(VorteilsseiteZugriffVerweigertException.class);

        String kurzlink = service.legeAn("pflege-partner-" + partnerId, vereinId, benutzerId);
        UUID seiteId = jdbc.queryForObject(
                "select id from vorteilsseite where kurzlink = ?", UUID.class, kurzlink);
        seitenIds.add(seiteId);
        legeBenutzerAn("partner@example.test");
        mockMvc.perform(get("/organisationen/{slug}/vorteilsseiten", "pflege-partner-" + partnerId)
                        .with(user("partner@example.test")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(kurzlink)))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "/vorteilsseite/" + kurzlink + "/vorschau")));
        mockMvc.perform(get("/v/{kurzlink}", kurzlink)).andExpect(status().isNotFound());

        UUID vorteilId = service.speichereVorteil(
                "pflege-partner-" + partnerId,
                kurzlink,
                null,
                new VorteilsseiteVorteilDaten(
                        VorteilArt.AKTION, "Beispielvorteil", "Konditionen nur als Text.",
                        VorteilZielgruppe.ALLE, "Bei der Partnerin", "Anderswo", null),
                benutzerId);
        service.erteileFreigabe("pflege-partner-" + partnerId, kurzlink, benutzerId);
        mockMvc.perform(get("/v/{kurzlink}", kurzlink)).andExpect(status().isNotFound());
        service.erteileFreigabe("pflege-verein-" + vereinId, kurzlink, benutzerId);
        mockMvc.perform(get("/v/{kurzlink}", kurzlink)).andExpect(status().isOk());

        assertThat(jdbc.queryForObject(
                "select count(*) from audit_log where benutzer_id = ? and ziel_id = ?",
                Integer.class, benutzerId, seiteId)).isEqualTo(4);
        String details = jdbc.queryForObject(
                "select details from audit_log where ziel_id = ? and aktion = 'VORTEIL_ANGELEGT'",
                String.class, seiteId);
        assertThat(details).contains(vorteilId.toString()).doesNotContain("Beispielvorteil");
    }

    @Test
    void einVertragGiltAlsVerbindungAuchOhneAngenommeneAnfrage() {
        UUID vereinId = UUID.randomUUID();
        UUID partnerId = UUID.randomUUID();
        UUID anfrageId = UUID.randomUUID();
        UUID vertragId = UUID.randomUUID();
        organisationsIds.addAll(List.of(vereinId, partnerId));
        anfrageIds.add(anfrageId);
        legeOrganisationAn(vereinId, "VEREIN", "Beispielverein", "vertrag-verein-" + vereinId,
                "SPORT", null);
        legeOrganisationAn(partnerId, "UNTERNEHMEN", "Beispiel Partnerin", "vertrag-partner-" + partnerId,
                null, "ANDERE");
        legeAnfrageAn(anfrageId, partnerId, vereinId, "ABGELEHNT");
        jdbc.update("""
                insert into vertrag (id, anfrage_id, status, org_name, org_id, sponsor_org_id,
                                     paket_name, preis_chf)
                values (?, ?, 'UNTERZEICHNET', 'Beispielverein', ?, ?, 'Beispielpaket', 0)
                """, vertragId, anfrageId, vereinId, partnerId);

        assertThat(verbindungen.istVerbunden(partnerId, vereinId)).isTrue();
    }

    @Test
    void teilenKitIstBerechtigungsgeschuetztUndLiefertEntwurfshinweisAuchImPdf() throws Exception {
        Vorteilsseite seite = neueSeite("abc2355d", VorteilsseiteStatus.ENTWURF);
        ablage.speichere(seite);
        String partnerSlug = jdbc.queryForObject(
                "select slug from organisation where id = ?", String.class, seite.partnerId());
        legeBenutzerAn("partner@example.test");
        when(rechte.kannOrganisationBearbeiten(seite.partnerId())).thenReturn(true);

        var kitAntwort = mockMvc.perform(get(
                        "/organisationen/{slug}/vorteilsseite/{kurzlink}/teilen",
                        partnerSlug, seite.kurzlink().wert())
                        .with(user("partner@example.test")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Noch nicht verteilen")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Versicherungspartnerin")))
                .andReturn();
        assertThat(kitAntwort.getResponse().getContentAsString())
                .contains("vorteilsseite-teilen.js", "mailto:?subject=", "%0A", seite.kurzlink().wert());

        byte[] pdfBytes = mockMvc.perform(get(
                        "/organisationen/{slug}/vorteilsseite/{kurzlink}/teilen/plakat.pdf",
                        partnerSlug, seite.kurzlink().wert())
                        .with(user("partner@example.test")))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("vorteilsseite-" + seite.kurzlink().wert() + ".pdf")))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
        assertThat(pdfBytes).isNotEmpty();
        try (PDDocument pdf = PDDocument.load(new ByteArrayInputStream(pdfBytes))) {
            String text = new PDFTextStripper().getText(pdf).replaceAll("\\s+", " ");
            assertThat(text).contains(
                    "Beispielverein", "Versicherungspartnerin", "/v/" + seite.kurzlink().wert(),
                    "Entwurf", "Noch nicht verteilen", "nicht freigegeben");
            boolean qrCodeGefunden = false;
            for (COSName name : pdf.getPage(0).getResources().getXObjectNames()) {
                if (pdf.getPage(0).getResources().getXObject(name) instanceof PDImageXObject bild) {
                    var bitmap = new BinaryBitmap(new HybridBinarizer(
                            new BufferedImageLuminanceSource(bild.getImage())));
                    assertThat(new MultiFormatReader().decode(bitmap).getText())
                            .isEqualTo("http://localhost:8080/v/" + seite.kurzlink().wert());
                    qrCodeGefunden = true;
                }
            }
            assertThat(qrCodeGefunden).isTrue();
        }

        when(rechte.kannOrganisationBearbeiten(seite.partnerId())).thenReturn(false);
        mockMvc.perform(get(
                        "/organisationen/{slug}/vorteilsseite/{kurzlink}/teilen",
                        partnerSlug, seite.kurzlink().wert())
                        .with(user("partner@example.test")))
                .andExpect(status().isForbidden());
    }

    @Test
    void pflegeformularBewahrtPflichtfeldfehlerUndWarntVorOfflineSeite() throws Exception {
        Vorteilsseite seite = neueSeite("abc2345e", VorteilsseiteStatus.ENTWURF);
        ablage.speichere(seite);
        legeBenutzerAn("partner@example.test");
        when(rechte.kannOrganisationBearbeiten(any())).thenReturn(true);
        String partnerSlug = jdbc.queryForObject(
                "select slug from organisation where id = ?", String.class, seite.partnerId());

        mockMvc.perform(post("/organisationen/{slug}/vorteilsseite/{kurzlink}/vorteile",
                        partnerSlug, seite.kurzlink().wert())
                        .with(user("partner@example.test"))
                        .with(csrf())
                        .param("art", "AKTION")
                        .param("titel", "Dieser Titel bleibt stehen")
                        .param("zielgruppe", "ALLE")
                        .param("hinweisPartnerin", "Hinweis bei der Partnerin")
                        .param("hinweisAnderswo", "Hinweis anderswo"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Dieser Titel bleibt stehen")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "bis der Verein erneut freigibt")));
    }

    @Test
    void vereinKannBausteinAnsehenAberNichtBearbeitenUndFremdeOrganisationIstGesperrt()
            throws Exception {
        Vorteilsseite seite = neueSeite("abc2345f", VorteilsseiteStatus.ENTWURF);
        ablage.speichere(seite);
        UUID vorteilId = seite.vorteile().getFirst().id();
        String vereinSlug = jdbc.queryForObject(
                "select slug from organisation where id = ?", String.class, seite.vereinId());
        String partnerSlug = jdbc.queryForObject(
                "select slug from organisation where id = ?", String.class, seite.partnerId());
        legeBenutzerAn("verein@example.test");
        legeBenutzerAn("fremd@example.test");
        when(rechte.kannOrganisationBearbeiten(any())).thenReturn(true);
        UUID andereOrganisationId = UUID.randomUUID();
        organisationsIds.add(andereOrganisationId);
        legeOrganisationAn(andereOrganisationId, "VEREIN", "Weiterer Beispielverein",
                "weiterer-verein-" + andereOrganisationId, "SPORT", null);

        mockMvc.perform(get("/organisationen/{slug}/vorteilsseite/{kurzlink}/pflege",
                        vereinSlug, seite.kurzlink().wert())
                        .with(user("verein@example.test")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Der Verein kann die Bausteine ansehen, aber nicht pflegen.")));

        mockMvc.perform(get("/organisationen/{slug}/vorteilsseite/{kurzlink}/vorteil/{vorteilId}",
                        vereinSlug, seite.kurzlink().wert(), vorteilId)
                        .with(user("verein@example.test")))
                .andExpect(status().isForbidden());

        when(rechte.kannOrganisationBearbeiten(any())).thenReturn(false);
        mockMvc.perform(get("/organisationen/{slug}/vorteilsseite/{kurzlink}/pflege",
                        partnerSlug, seite.kurzlink().wert())
                        .with(user("fremd@example.test")))
                .andExpect(status().isForbidden());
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

    private void legeAnfrageAn(UUID id, UUID partnerId, UUID vereinId, String status) {
        jdbc.update("""
                insert into sponsoring_anfrage
                    (id, paket_id, anfragender_org_id, empfaenger_org_id, status, betreff, created_at, updated_at)
                values (?, null, ?, ?, ?, 'Beispielanfrage', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, id, partnerId, vereinId, status);
    }

    private void legeBenutzerAn(String email) {
        UUID id = UUID.randomUUID();
        benutzerIds.add(id);
        jdbc.update("""
                insert into app_user (id, email, passwort_hash, anzeigename)
                values (?, ?, 'nicht-verwendet', 'Beispiel Benutzer')
                """, id, email);
    }
}
