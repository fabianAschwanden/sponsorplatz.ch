package ch.sponsorplatz.vorteilsseite.adapter.out.persistenz;

import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import ch.sponsorplatz.projekt.MedienAssetService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteAblage;
import ch.sponsorplatz.vorteilsseite.application.BeitragEingabe;
import ch.sponsorplatz.vorteilsseite.application.BeitragFotoUpload;
import ch.sponsorplatz.vorteilsseite.application.BeitragPflegeView;
import ch.sponsorplatz.vorteilsseite.application.BeitragView;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeitragService;
import ch.sponsorplatz.vorteilsseite.application.PartnerbetriebAblagePort;
import ch.sponsorplatz.vorteilsseite.application.PartnerbetriebEingabe;
import ch.sponsorplatz.vorteilsseite.application.PartnerbetriebOrganisationNichtGeprueftException;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseitePartnerbetriebService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteRechtePort;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteReichweitePort;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteReichweiteService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteService;
import ch.sponsorplatz.vorteilsseite.adapter.in.web.VorteilsseiteBeratungFormDto;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteVerbindungPort;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteVorteilDaten;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteZugriffVerweigertException;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteNichtGefundenException;
import ch.sponsorplatz.vorteilsseite.domain.Kurzlink;
import ch.sponsorplatz.vorteilsseite.domain.ReichweiteArt;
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
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.io.ByteArrayInputStream;
import java.sql.Date;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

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
@TestPropertySource(properties = "sponsorplatz.funktion.kontakte=true")
@ExtendWith(OutputCaptureExtension.class)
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
    @Autowired private MedienAssetService medien;
    @Autowired private VorteilsseiteAblage ablage;
    @Autowired private VorteilsseiteReichweitePort reichweite;
    @Autowired private VorteilsseiteReichweiteService reichweiteService;
    @Autowired private VorteilsseiteService service;
    @Autowired private VorteilsseiteBeitragService beitragsService;
    @Autowired private VorteilsseitePartnerbetriebService partnerbetriebService;
    @Autowired private PartnerbetriebAblagePort partnerbetriebe;
    @Autowired private VorteilsseiteVerbindungPort verbindungen;
    @MockitoBean private VorteilsseiteRechtePort rechte;

    private final List<UUID> seitenIds = new ArrayList<>();
    private final List<UUID> organisationsIds = new ArrayList<>();
    private final List<UUID> anfrageIds = new ArrayList<>();
    private final List<UUID> benutzerIds = new ArrayList<>();
    private final List<UUID> medienIds = new ArrayList<>();

    @AfterEach
    void bereinigeDaten() {
        medienIds.forEach(medien::loesche);
        seitenIds.forEach(id -> {
            List<UUID> einwilligungsIds = jdbc.queryForList(
                    "select einwilligung_id from lead where bezug_art = 'VORTEILSSEITE' and bezug_id = ?",
                    UUID.class, id);
            jdbc.update("delete from lead where bezug_art = 'VORTEILSSEITE' and bezug_id = ?", id);
            einwilligungsIds.forEach(einwilligungsId ->
                    jdbc.update("delete from einwilligung where id = ?", einwilligungsId));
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
        medienIds.clear();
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
    void zaehltAufrufeUndBeratungsanfragenOhneCookieOderPersonenbezogeneSpalten(
            CapturedOutput ausgabe) throws Exception {
        Vorteilsseite seite = neueSeite("abc23656", VorteilsseiteStatus.FREIGEGEBEN);
        ablage.speichere(seite);

        var normal = mockMvc.perform(get("/v/{kurzlink}", seite.kurzlink().wert())
                        .header("User-Agent", "ReichweiteKennungNichtLoggen")
                        .with(request -> {
                            request.setRemoteAddr("192.0.2.253");
                            return request;
                        }))
                .andExpect(status().isOk())
                .andReturn();
        var qr = mockMvc.perform(get("/v/{kurzlink}", seite.kurzlink().wert())
                        .queryParam("q", "1")
                        .header("User-Agent", "Mozilla/5.0"))
                .andExpect(status().isOk())
                .andReturn();
        mockMvc.perform(get("/v/{kurzlink}", seite.kurzlink().wert())
                        .header("User-Agent", "Googlebot/2.1"))
                .andExpect(status().isOk());
        when(rechte.kannOrganisationBearbeiten(any())).thenReturn(true);
        String partnerSlug = jdbc.queryForObject(
                "select slug from organisation where id = ?", String.class, seite.partnerId());
        assertThat(service.findeVorschau(partnerSlug, seite.kurzlink().wert())).isPresent();

        assertThat(normal.getResponse().getHeader("Set-Cookie")).isNull();
        assertThat(qr.getResponse().getHeader("Set-Cookie")).isNull();
        reichweiteService.erfasseBeratungsanfrage(seite.kurzlink().wert(), "Mozilla/5.0");
        assertThat(ausgabe.getOut() + ausgabe.getErr())
                .doesNotContain("192.0.2.253", "ReichweiteKennungNichtLoggen");

        Map<String, Long> zaehlungen = new HashMap<>();
        jdbc.query("""
                SELECT art, anzahl
                FROM reichweite_tag
                WHERE vorteilsseite_id = ?
                """, result -> {
            zaehlungen.put(result.getString("art"), result.getLong("anzahl"));
        }, seite.id());
        assertThat(zaehlungen).containsExactlyInAnyOrderEntriesOf(Map.of(
                "AUFRUF", 1L, "AUFRUF_QR", 1L, "BERATUNGSANFRAGE", 1L));
        assertThat(jdbc.queryForList("""
                SELECT column_name
                FROM information_schema.columns
                WHERE table_name = 'reichweite_tag'
                ORDER BY ordinal_position
                """, String.class))
                .containsExactly("vorteilsseite_id", "tag", "art", "anzahl");
    }

    @Test
    void gleichzeitigeAufrufeWerdenAtomarHochgezaehlt() throws Exception {
        Vorteilsseite seite = neueSeite("abc23657", VorteilsseiteStatus.ENTWURF);
        ablage.speichere(seite);
        int anzahlThreads = 8;
        int aufrufeJeThread = 20;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(anzahlThreads);
        List<Future<?>> aufgaben = new ArrayList<>();

        try {
            for (int thread = 0; thread < anzahlThreads; thread++) {
                aufgaben.add(executor.submit(() -> {
                    start.await();
                    for (int aufruf = 0; aufruf < aufrufeJeThread; aufruf++) {
                        reichweite.zaehle(seite.id(), LocalDate.of(2026, 12, 24), ReichweiteArt.AUFRUF);
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> aufgabe : aufgaben) {
                aufgabe.get(30, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(10, TimeUnit.SECONDS);
        }

        assertThat(jdbc.queryForObject("""
                SELECT anzahl FROM reichweite_tag
                WHERE vorteilsseite_id = ? AND tag = ? AND art = 'AUFRUF'
                """, Long.class, seite.id(), Date.valueOf(LocalDate.of(2026, 12, 24))))
                .isEqualTo((long) anzahlThreads * aufrufeJeThread);
    }

    @Test
    void vereinUndAgenturSehenDieselbeUebersichtUndFremdeOrganisationErhaelt404() throws Exception {
        Vorteilsseite seite = neueSeite("abc23658", VorteilsseiteStatus.ENTWURF);
        ablage.speichere(seite);
        when(rechte.kannOrganisationBearbeiten(any())).thenReturn(true);
        LocalDate heute = LocalDate.now(ZoneId.of("Europe/Zurich"));
        reichweite.zaehle(seite.id(), heute, ReichweiteArt.AUFRUF);
        String vereinSlug = jdbc.queryForObject(
                "select slug from organisation where id = ?", String.class, seite.vereinId());
        String partnerSlug = jdbc.queryForObject(
                "select slug from organisation where id = ?", String.class, seite.partnerId());

        legeBenutzerAn("verein@example.test");
        legeBenutzerAn("partner@example.test");
        legeBenutzerAn("fremd@example.test");
        assertThat(reichweiteService.findeUebersicht(vereinSlug, seite.kurzlink().wert()).tage())
                .hasSize(30);
        var vereinsantwort = mockMvc.perform(get(
                        "/organisationen/{slug}/vorteilsseite/{kurzlink}/reichweite",
                        vereinSlug, seite.kurzlink().wert())
                        .with(user("verein@example.test")))
                .andReturn();
        assertThat(vereinsantwort.getResponse().getStatus())
                .as(vereinsantwort.getResponse().getContentAsString())
                .isEqualTo(200);
        String vereinsansicht = vereinsantwort.getResponse().getContentAsString();
        String partneransicht = mockMvc.perform(get(
                        "/organisationen/{slug}/vorteilsseite/{kurzlink}/reichweite",
                        partnerSlug, seite.kurzlink().wert())
                        .with(user("partner@example.test")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(tageszahlen(vereinsansicht)).isEqualTo(tageszahlen(partneransicht));
        assertThat(tageszahlen(vereinsansicht)).contains("<td>1</td>");
        mockMvc.perform(get(
                        "/organisationen/{slug}/vorteilsseite/{kurzlink}/reichweite",
                        "fremde-organisation", seite.kurzlink().wert())
                        .with(user("fremd@example.test")))
                .andExpect(status().isNotFound());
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
                            .isEqualTo("http://localhost:8080/v/" + seite.kurzlink().wert() + "?q=1");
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

    @Test
    void vereinUndPartnerBearbeitenNurEigeneBeitraegeUndFremdeOrganisationErhaelt404() throws Exception {
        Vorteilsseite seite = neueSeite("mnp23456", VorteilsseiteStatus.FREIGEGEBEN);
        ablage.speichere(seite);
        when(rechte.kannOrganisationBearbeiten(any())).thenReturn(true);
        String vereinSlug = slug(seite.vereinId());
        String partnerSlug = slug(seite.partnerId());

        UUID partnerBeitrag = beitragsService.speichere(
                partnerSlug, seite.kurzlink().wert(), null,
                new BeitragEingabe("Partnerbeitrag", "Text vom Partner", null, null, null), null);
        UUID vereinsBeitrag = beitragsService.speichere(
                vereinSlug, seite.kurzlink().wert(), null,
                new BeitragEingabe("Vereinsbeitrag", "Text vom Verein", null, null, null), null);

        assertThat(beitragsService.pflege(vereinSlug, seite.kurzlink().wert()).beitraege())
                .filteredOn(BeitragPflegeView::eigenerBeitrag)
                .extracting(BeitragPflegeView::titel)
                .containsExactly("Vereinsbeitrag");
        assertThat(beitragsService.pflege(partnerSlug, seite.kurzlink().wert()).beitraege())
                .filteredOn(BeitragPflegeView::eigenerBeitrag)
                .extracting(BeitragPflegeView::titel)
                .containsExactly("Partnerbeitrag");

        assertThatThrownBy(() -> beitragsService.speichere(
                vereinSlug, seite.kurzlink().wert(), partnerBeitrag,
                new BeitragEingabe("Fremde Änderung", "Text", null, null, null), null))
                .isInstanceOf(VorteilsseiteNichtGefundenException.class);
        assertThatThrownBy(() -> beitragsService.entferne(
                partnerSlug, seite.kurzlink().wert(), vereinsBeitrag))
                .isInstanceOf(VorteilsseiteNichtGefundenException.class);

        legeBenutzerAn("fremd@example.test");
        mockMvc.perform(get(
                        "/organisationen/{slug}/vorteilsseite/{kurzlink}/beitrag/{beitragId}",
                        "fremde-organisation", seite.kurzlink().wert(), partnerBeitrag)
                        .with(user("fremd@example.test")))
                .andExpect(status().isNotFound());
    }

    @Test
    void oeffentlicheSeiteZeigtDreiNeuesteBeitraegeUndEscapedTextMitLazyFoto() throws Exception {
        Vorteilsseite seite = neueSeite("pqr23456", VorteilsseiteStatus.FREIGEGEBEN);
        ablage.speichere(seite);
        when(rechte.kannOrganisationBearbeiten(any())).thenReturn(true);
        String partnerSlug = slug(seite.partnerId());
        String vereinSlug = slug(seite.vereinId());

        beitragsService.speichere(partnerSlug, seite.kurzlink().wert(), null,
                new BeitragEingabe("Alter Beitrag", "Nicht mehr aktuell", LocalDate.of(2026, 12, 1),
                        null, null), null);
        beitragsService.speichere(vereinSlug, seite.kurzlink().wert(), null,
                new BeitragEingabe("Beitrag des Vereins", "Vereinstext", LocalDate.of(2026, 12, 23),
                        null, null), null);
        beitragsService.speichere(partnerSlug, seite.kurzlink().wert(), null,
                new BeitragEingabe("Beitrag des Partners", "Partnertext", LocalDate.of(2026, 12, 24),
                        null, null), null);
        beitragsService.speichere(vereinSlug, seite.kurzlink().wert(), null,
                new BeitragEingabe("<script>alert(1)</script>", "<img src=x onerror=alert(1)>",
                        LocalDate.of(2026, 12, 25), null, "Beispielbild"),
                new BeitragFotoUpload("beispiel.png", "image/png", new byte[] {1, 2, 3}));
        UUID fotoId = jdbc.queryForObject(
                "select foto_id from beitrag where vorteilsseite_id = ? and foto_id is not null",
                UUID.class, seite.id());
        medienIds.add(fotoId);

        assertThat(beitragsService.oeffentlicheBeitraege(seite.kurzlink().wert()))
                .extracting(BeitragView::titel)
                .containsExactly("<script>alert(1)</script>", "Beitrag des Partners", "Beitrag des Vereins");

        String html = mockMvc.perform(get("/v/{kurzlink}", seite.kurzlink().wert()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String beitraegeHtml = html.substring(html.indexOf("vorteilsseite-beitraege"));
        assertThat(beitraegeHtml.indexOf("&lt;script&gt;alert(1)&lt;/script&gt;"))
                .isLessThan(beitraegeHtml.indexOf("Beitrag des Partners"));
        assertThat(beitraegeHtml.indexOf("Beitrag des Partners"))
                .isLessThan(beitraegeHtml.indexOf("Beitrag des Vereins"));
        assertThat(html).doesNotContain("Alter Beitrag", "<script>alert(1)", "<img src=x onerror=alert(1)>")
                .doesNotContain("Muster Partnerin")
                .contains("&lt;img src=x onerror=alert(1)&gt;", "/medien/" + fotoId,
                        "alt=\"Beispielbild\"", "loading=\"lazy\"");

        mockMvc.perform(get("/medien/{id}", fotoId))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"));
    }

    @Test
    void oeffentlicherPartnerbeitragNenntPartnerinNurBeiFreigabe() throws Exception {
        when(rechte.kannOrganisationBearbeiten(any())).thenReturn(true);
        Vorteilsseite ohneNamensfreigabe = neueSeite("abc23889", VorteilsseiteStatus.FREIGEGEBEN);
        ablage.speichere(ohneNamensfreigabe);
        beitragsService.speichere(
                slug(ohneNamensfreigabe.partnerId()),
                ohneNamensfreigabe.kurzlink().wert(),
                null,
                new BeitragEingabe("Beitrag der Partnerin", "Beispieltext", LocalDate.now(), null, null),
                null);

        String neutralesHtml = mockMvc.perform(get("/v/{kurzlink}", ohneNamensfreigabe.kurzlink().wert()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(neutralesHtml).contains("Versicherungspartnerin").doesNotContain("Muster Partnerin");

        Vorteilsseite mitNamensfreigabe = neueSeiteMitNamensfreigabe("abc2388a");
        ablage.speichere(mitNamensfreigabe);
        beitragsService.speichere(
                slug(mitNamensfreigabe.partnerId()),
                mitNamensfreigabe.kurzlink().wert(),
                null,
                new BeitragEingabe("Beitrag der Partnerin", "Beispieltext", LocalDate.now(), null, null),
                null);

        String namentlichesHtml = mockMvc.perform(get("/v/{kurzlink}", mitNamensfreigabe.kurzlink().wert()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(namentlichesHtml).contains("Muster Partnerin");
    }

    @Test
    void beratungsanfrageIstInDerProduktionsketteMitCsrfOeffentlichUndOhneCsrfGesperrt() throws Exception {
        Vorteilsseite seite = neueSeiteMitNamensfreigabe("abc2388b");
        ablage.speichere(seite);
        var angezeigteSeite = mockMvc.perform(get("/v/{kurzlink}", seite.kurzlink().wert()))
                .andExpect(status().isOk())
                .andReturn();
        VorteilsseiteBeratungFormDto form = (VorteilsseiteBeratungFormDto) angezeigteSeite.getModelAndView()
                .getModel()
                .get(ModelAttributeNames.VORTEILSSEITE_BERATUNGSFORM);

        mockMvc.perform(post("/v/{kurzlink}/beratung", seite.kurzlink().wert())
                        .param("vorname", "Beispiel")
                        .param("nachname", "Kontakt")
                        .param("email", "kontakt@example.test")
                        .param("einwilligung", "true")
                        .param("einwilligungsKennung", form.getEinwilligungsKennung())
                        .with(csrf())
                        .with(request -> {
                            request.setRemoteAddr("198.51.100.41");
                            return request;
                        }))
                .andExpect(status().is3xxRedirection());

        assertThat(jdbc.queryForObject(
                "select count(*) from lead where bezug_art = 'VORTEILSSEITE' and bezug_id = ?",
                Integer.class, seite.id())).isEqualTo(1);

        mockMvc.perform(post("/v/{kurzlink}/beratung", seite.kurzlink().wert())
                        .param("vorname", "Beispiel")
                        .param("nachname", "Kontakt")
                        .param("email", "kontakt@example.test")
                        .param("einwilligung", "true")
                        .param("einwilligungsKennung", form.getEinwilligungsKennung())
                        .with(request -> {
                            request.setRemoteAddr("198.51.100.42");
                            return request;
                        }))
                .andExpect(status().isForbidden());

        assertThat(jdbc.queryForObject(
                "select count(*) from lead where bezug_art = 'VORTEILSSEITE' and bezug_id = ?",
                Integer.class, seite.id())).isEqualTo(1);
    }

    @Test
    void partnerbetriebeWerdenErfasstGeaendertUndGeloeschtUndNurGepruefteLokalePartnerVerknuepft()
            throws Exception {
        Vorteilsseite seite = neueSeite("abc23888", VorteilsseiteStatus.FREIGEGEBEN);
        ablage.speichere(seite);
        when(rechte.kannOrganisationBearbeiten(any())).thenReturn(true);
        String partnerSlug = slug(seite.partnerId());
        String vereinSlug = slug(seite.vereinId());
        UUID benutzerId = UUID.randomUUID();

        UUID lokalerPartnerId = UUID.randomUUID();
        organisationsIds.add(lokalerPartnerId);
        legeOrganisationAn(
                lokalerPartnerId, "UNTERNEHMEN", "Beispielbetrieb", "lokaler-partner-" + lokalerPartnerId,
                null, "ANDERE");
        jdbc.update("""
                insert into sponsor_profil (organisation_id, sponsor_art)
                values (?, 'LOKALER_PARTNER')
                """, lokalerPartnerId);

        UUID aktiverPartnerId = UUID.randomUUID();
        organisationsIds.add(aktiverPartnerId);
        legeOrganisationAn(
                aktiverPartnerId, "UNTERNEHMEN", "Aktiver Beispielbetrieb",
                "aktiver-partner-" + aktiverPartnerId, null, "ANDERE");
        jdbc.update("update organisation set status = 'ACTIVE' where id = ?", aktiverPartnerId);
        jdbc.update("""
                insert into sponsor_profil (organisation_id, sponsor_art)
                values (?, 'LOKALER_PARTNER')
                """, aktiverPartnerId);

        UUID partnerbetriebId = partnerbetriebService.speichere(
                vereinSlug,
                seite.kurzlink().wert(),
                null,
                new PartnerbetriebEingabe(
                        "Beispielbetrieb", "Beispielort", "Ein Beispielvorteil",
                        "https://example.test/vorteil?quelle=unveraendert", lokalerPartnerId),
                benutzerId);

        assertThat(partnerbetriebe.findeNachId(partnerbetriebId)).get().satisfies(partnerbetrieb -> {
            assertThat(partnerbetrieb.organisationId()).isEqualTo(lokalerPartnerId);
            assertThat(partnerbetrieb.link()).isEqualTo("https://example.test/vorteil?quelle=unveraendert");
        });
        assertThat(ablage.findeNachKurzlink(seite.kurzlink().wert()).orElseThrow().seite().status())
                .isEqualTo(VorteilsseiteStatus.ENTWURF);

        UUID ungepruefterPartnerId = UUID.randomUUID();
        organisationsIds.add(ungepruefterPartnerId);
        legeOrganisationAn(
                ungepruefterPartnerId, "UNTERNEHMEN", "Ungeprüfter Betrieb",
                "ungepruefter-partner-" + ungepruefterPartnerId, null, "ANDERE");
        jdbc.update("update organisation set status = 'PENDING' where id = ?", ungepruefterPartnerId);
        jdbc.update("""
                insert into sponsor_profil (organisation_id, sponsor_art)
                values (?, 'LOKALER_PARTNER')
                """, ungepruefterPartnerId);

        assertThat(partnerbetriebService.pflege(partnerSlug, seite.kurzlink().wert()).lokalePartner())
                .extracting(partner -> partner.id())
                .contains(lokalerPartnerId, aktiverPartnerId)
                .doesNotContain(ungepruefterPartnerId);
        assertThatThrownBy(() -> partnerbetriebService.speichere(
                partnerSlug,
                seite.kurzlink().wert(),
                null,
                new PartnerbetriebEingabe(
                        "Ungeprüfter Betrieb", "Beispielort", "Ein Beispielvorteil", null,
                        ungepruefterPartnerId),
                benutzerId))
                .isInstanceOf(PartnerbetriebOrganisationNichtGeprueftException.class);

        service.erteileFreigabe(partnerSlug, seite.kurzlink().wert(), benutzerId);
        service.erteileFreigabe(vereinSlug, seite.kurzlink().wert(), benutzerId);
        legeBenutzerAn("partner@example.test");
        mockMvc.perform(get("/v/{kurzlink}", seite.kurzlink().wert()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Hier löst du deinen Vorteil ein")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "href=\"https://example.test/vorteil?quelle=unveraendert\"")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("utm_"))));

        partnerbetriebService.speichere(
                partnerSlug,
                seite.kurzlink().wert(),
                partnerbetriebId,
                new PartnerbetriebEingabe(
                        "Beispielbetrieb", "Neuer Beispielort", "Ein geänderter Vorteil",
                        "https://example.test/vorteil?quelle=unveraendert", aktiverPartnerId),
                benutzerId);
        assertThat(partnerbetriebe.findeNachId(partnerbetriebId)).get().satisfies(partnerbetrieb -> {
            assertThat(partnerbetrieb.organisationId()).isEqualTo(aktiverPartnerId);
            assertThat(partnerbetrieb.ort()).isEqualTo("Neuer Beispielort");
            assertThat(partnerbetrieb.vorteil()).isEqualTo("Ein geänderter Vorteil");
        });
        assertThat(ablage.findeNachKurzlink(seite.kurzlink().wert()).orElseThrow().seite().status())
                .isEqualTo(VorteilsseiteStatus.ENTWURF);
        mockMvc.perform(get(
                        "/organisationen/{slug}/vorteilsseite/{kurzlink}/partnerbetrieb/{id}",
                        "fremde-organisation", seite.kurzlink().wert(), partnerbetriebId)
                        .with(user("partner@example.test")))
                .andExpect(status().isNotFound());

        partnerbetriebService.entferne(
                partnerSlug, seite.kurzlink().wert(), partnerbetriebId, benutzerId);
        assertThat(partnerbetriebe.findeNachId(partnerbetriebId)).isEmpty();
        assertThat(ablage.findeNachKurzlink(seite.kurzlink().wert()).orElseThrow().seite().status())
                .isEqualTo(VorteilsseiteStatus.ENTWURF);
    }

    private String slug(UUID organisationId) {
        return jdbc.queryForObject(
                "select slug from organisation where id = ?", String.class, organisationId);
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

    private Vorteilsseite neueSeiteMitNamensfreigabe(String kurzlink) {
        Vorteilsseite seite = neueSeite(kurzlink, VorteilsseiteStatus.FREIGEGEBEN);
        return new Vorteilsseite(
                seite.id(),
                seite.vereinId(),
                seite.partnerId(),
                seite.kurzlink(),
                true,
                seite.status(),
                seite.freigabeVereinAm(),
                seite.freigabePartnerAm(),
                seite.einloesenSchritte(),
                seite.vorteile());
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

    private static String tageszahlen(String html) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("<tbody>(.*?)</tbody>", java.util.regex.Pattern.DOTALL)
                .matcher(html);
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }
}
