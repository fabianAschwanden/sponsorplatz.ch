package ch.sponsorplatz.anlass.application;

import ch.sponsorplatz.anfrage.SponsoringAnfrageService;
import ch.sponsorplatz.engagement.application.EngagementAbfragen;
import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.OrganisationsLoeschauftragService;
import ch.sponsorplatz.organisation.SponsorBranche;
import ch.sponsorplatz.projekt.Event;
import ch.sponsorplatz.projekt.EventService;
import ch.sponsorplatz.projekt.EntityTyp;
import ch.sponsorplatz.projekt.AssetTyp;
import ch.sponsorplatz.projekt.MedienAsset;
import ch.sponsorplatz.projekt.MedienAssetService;
import ch.sponsorplatz.projekt.Projekt;
import ch.sponsorplatz.projekt.ProjektRepository;
import ch.sponsorplatz.projekt.Sichtbarkeit;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.projekt.SponsoringPaketRepository;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import ch.sponsorplatz.shared.storage.StorageObjectNotFoundException;
import ch.sponsorplatz.shared.storage.StorageService;
import ch.sponsorplatz.sponsorart.application.SponsorArtSpeicherPort;
import ch.sponsorplatz.sponsorart.domain.SponsorArt;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles({"prod", "funktionen-an"})
class AnlassPostgresIT {

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "anlass_postgres");
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private EventService events;
    @Autowired private MedienAssetService medienAssetService;
    @Autowired private StorageService storageService;
    @Autowired private OrganisationsLoeschauftragService organisationsLoeschung;
    @Autowired private AnlassService anlaesse;
    @Autowired private ProjektRepository projekte;
    @Autowired private SponsoringPaketRepository pakete;
    @Autowired private SponsoringAnfrageService anfragen;
    @Autowired private EngagementAbfragen engagemente;
    @Autowired private GegenleistungPaketAnwendung gegenleistungen;
    @Autowired private SponsorArtSpeicherPort sponsorArten;
    @Value("${sponsorplatz.storage.lokal.basis-pfad}")
    private String storageBasisPfad;

    @Test
    void oeffentlicheSeiteUndTeilnahmeSpeichernKeinePersonendatenOderCookies() throws Exception {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Event event = neuerAnlass(verein);
        var verwaltung = anlaesse.konfiguriere(
                verein.getId(), verein.getSlug(), event.getId(), true, "Beispielangebot", null, true);

        MvcResult seite = mockMvc.perform(get("/a/{kurzlink}", verwaltung.kurzlink()))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(seite.getResponse().getHeader("Set-Cookie")).isNull();
        assertThat(seite.getResponse().getContentAsString())
                .contains("Beispielanlass", "Beispielort", "Beispielangebot");

        AnlassSeiteView view = (AnlassSeiteView) seite.getModelAndView().getModel()
                .get(ModelAttributeNames.ANLASS_SEITE_VIEW);
        MvcResult teilnahme = mockMvc.perform(post("/a/{kurzlink}/teilnahme", verwaltung.kurzlink())
                        .param("anlassCsrf", view.teilnahmeCsrfToken())
                        .with(request -> {
                            request.setRemoteAddr("198.51.100.31");
                            return request;
                        }))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(teilnahme.getResponse().getHeader("Set-Cookie")).isNull();
        assertThat(teilnahme.getResponse().getContentAsString()).containsPattern("[0-9]{12}");
        assertThat(jdbc.queryForObject(
                "select count(*) from event_teilnahme where event_id = ?", Integer.class, event.getId()))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select losnummer from event_teilnahme where event_id = ?", String.class, event.getId()))
                .matches("[0-9]{12}");
        assertThat(jdbc.queryForList("""
                select column_name from information_schema.columns
                 where table_name = 'event_teilnahme' order by ordinal_position
                """, String.class)).containsExactly("event_id", "losnummer", "erstellt_am");

        anlaesse.konfiguriere(
                verein.getId(), verein.getSlug(), event.getId(), false, "Beispielangebot", null, true);
        mockMvc.perform(get("/a/{kurzlink}", verwaltung.kurzlink())).andExpect(status().isNotFound());
        mockMvc.perform(get("/a/{kurzlink}", "unbekannter-kurzlink")).andExpect(status().isNotFound());
    }

    @Test
    void postgresErlaubtEventAlsMedienEntityUndLehntUnbekanntenWertAb() {
        UUID eventId = UUID.randomUUID();
        jdbc.update("""
                insert into medien_asset
                    (dateiname, content_type, groesse_bytes, storage_pfad, entity_typ, entity_id, asset_typ)
                values (?, ?, ?, ?, ?, ?, ?)
                """, "bild.jpg", "image/jpeg", 12L, "event/" + eventId + "/bild.jpg",
                EntityTyp.EVENT.name(), eventId, AssetTyp.COVER.name());

        assertThat(jdbc.queryForObject(
                "select count(*) from medien_asset where entity_typ = 'EVENT' and entity_id = ?",
                Integer.class, eventId)).isEqualTo(1);
        assertThatThrownBy(() -> jdbc.update("""
                insert into medien_asset
                    (dateiname, content_type, groesse_bytes, storage_pfad, entity_typ, entity_id, asset_typ)
                values (?, ?, ?, ?, ?, ?, ?)
                """, "bild.jpg", "image/jpeg", 12L, "event/" + eventId + "/ungültig.jpg",
                "UNBEKANNT", UUID.randomUUID(), AssetTyp.COVER.name()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void anlassloeschungEntferntMedienDatensatzUndDatei() {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Event event = neuerAnlass(verein);
        MedienAsset bild = medienAssetService.speichereBytes(
                new byte[] {1, 2, 3}, "anlass.jpg", "image/jpeg",
                EntityTyp.EVENT, event.getId(), AssetTyp.COVER);

        events.loesche(verein.getId(), event.getId());

        assertThatThrownBy(() -> events.findeNachId(event.getId()))
                .isInstanceOf(ch.sponsorplatz.shared.exception.NotFoundException.class);
        assertThat(medienAssetService.findeNachId(bild.getId())).isEmpty();
        assertThatThrownBy(() -> storageService.ladeAlsResource(bild.getStoragePfad()))
                .isInstanceOf(StorageObjectNotFoundException.class);
    }

    @Test
    void organisationsloeschungEntferntAlleAnlassbilderAuchWennEinDateifehlerAuftritt() throws IOException {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        List<Event> anlaesseDerOrganisation = List.of(neuerAnlass(verein), neuerAnlass(verein), neuerAnlass(verein));
        List<MedienAsset> bilder = new ArrayList<>();
        for (Event event : anlaesseDerOrganisation) {
            bilder.add(medienAssetService.speichereBytes(
                    new byte[] {1, 2, 3}, "anlass.jpg", "image/jpeg",
                    EntityTyp.EVENT, event.getId(), AssetTyp.COVER));
        }
        List<Event> sortierteAnlaesse = events.findeNachOrg(verein.getId());
        MedienAsset erstesBild = bilder.stream()
                .filter(bild -> bild.getEntityId().equals(sortierteAnlaesse.getFirst().getId()))
                .findFirst()
                .orElseThrow();
        Path marker = macheStoragePfadNichtLoeschbar(erstesBild.getStoragePfad());
        UUID auftragId = UUID.randomUUID();
        jdbc.update("""
                insert into organisations_loeschauftrag (id, organisation_id, status, angefordert_am)
                values (?, ?, 'OFFEN', current_timestamp)
                """, auftragId, verein.getId());

        try {
            organisationsLoeschung.fuehreAus(auftragId);

            for (MedienAsset bild : bilder) {
                assertThat(medienAssetService.findeNachId(bild.getId())).isEmpty();
            }
            assertThat(Files.exists(marker)).isTrue();
            for (MedienAsset bild : bilder) {
                if (!bild.getId().equals(erstesBild.getId())) {
                    assertThatThrownBy(() -> storageService.ladeAlsResource(bild.getStoragePfad()))
                            .isInstanceOf(StorageObjectNotFoundException.class);
                }
            }
            assertThat(jdbc.queryForObject(
                    "select status from organisations_loeschauftrag where id = ?", String.class, auftragId))
                    .isEqualTo("AUSGEFUEHRT");
        } finally {
            Files.deleteIfExists(marker);
            Files.deleteIfExists(marker.getParent());
        }
    }

    @Test
    void ersetzenSpeichertNeuesBildBevorEsDasAlteEntfernt() {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Event event = neuerAnlass(verein);
        MedienAsset alt = medienAssetService.speichereBytes(
                new byte[] {1, 2, 3}, "alt.jpg", "image/jpeg",
                EntityTyp.EVENT, event.getId(), AssetTyp.COVER);

        events.speichereBild(verein.getId(), event.getId(),
                new MockMultipartFile("datei", "neu.png", "image/png", new byte[] {4, 5, 6}));

        List<MedienAsset> bilder = medienAssetService.findeNachEntity(EntityTyp.EVENT, event.getId());
        assertThat(bilder).hasSize(1);
        assertThat(bilder.getFirst().getDateiname()).isEqualTo("neu.png");
        assertThat(medienAssetService.findeNachId(alt.getId())).isEmpty();
        assertThatThrownBy(() -> storageService.ladeAlsResource(alt.getStoragePfad()))
                .isInstanceOf(StorageObjectNotFoundException.class);
    }

    @Test
    @org.springframework.security.test.context.support.WithMockUser(
            username = BetriebsUmgebung.ADMIN_EMAIL, roles = "PLATFORM_ADMIN")
    void ersetzenMeldetErfolgWennAltesBildNichtEntferntWerdenKann() throws Exception {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Event event = neuerAnlass(verein);
        MedienAsset alt = medienAssetService.speichereBytes(
                new byte[] {1, 2, 3}, "alt.jpg", "image/jpeg",
                EntityTyp.EVENT, event.getId(), AssetTyp.COVER);
        Path marker = macheStoragePfadNichtLoeschbar(alt.getStoragePfad());

        try {
            MvcResult antwort = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                            .multipart("/organisationen/{slug}/events/{eventId}/bild", verein.getSlug(), event.getId())
                            .file(new MockMultipartFile("datei", "neu.png", "image/png", new byte[] {4, 5, 6}))
                            .with(csrf()))
                    .andExpect(status().is3xxRedirection())
                    .andReturn();

            assertThat(antwort.getFlashMap().get(ModelAttributeNames.ERFOLGS_MELDUNG))
                    .isEqualTo("eventBild.erfolg.gespeichert");
            List<MedienAsset> bilder = medienAssetService.findeNachEntity(EntityTyp.EVENT, event.getId());
            assertThat(bilder).hasSize(1);
            assertThat(bilder.getFirst().getDateiname()).isEqualTo("neu.png");
            assertThat(storageService.ladeAlsResource(bilder.getFirst().getStoragePfad()).exists()).isTrue();
            assertThat(medienAssetService.findeNachId(alt.getId())).isEmpty();
            assertThat(Files.exists(marker)).isTrue();
        } finally {
            Files.deleteIfExists(marker);
            Files.deleteIfExists(marker.getParent());
        }
    }

    @Test
    @org.springframework.security.test.context.support.WithMockUser(
            username = BetriebsUmgebung.ADMIN_EMAIL, roles = "PLATFORM_ADMIN")
    void uploadMitPfadteilenImDateinamenBleibtInDerMedienablage() throws Exception {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Event event = neuerAnlass(verein);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/organisationen/{slug}/events/{eventId}/bild", verein.getSlug(), event.getId())
                        .file(new MockMultipartFile(
                                "datei", "../../../../../../aussenseite.png", "image/png", new byte[] {1, 2, 3}))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());

        MedienAsset bild = medienAssetService.findeNachEntity(EntityTyp.EVENT, event.getId()).getFirst();
        assertThat(bild.getStoragePfad())
                .matches("event/" + event.getId() + "/[0-9a-f-]{36}\\.png")
                .doesNotContain("..", "aussenseite");
        assertThat(storageService.ladeAlsResource(bild.getStoragePfad()).exists()).isTrue();
    }

    @Test
    void fehlgeschlagenerCommitLaesstAltesBildUndEntferntNeues() throws Exception {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Event event = neuerAnlass(verein);
        MedienAsset alt = medienAssetService.speichereBytes(
                new byte[] {1, 2, 3}, "alt.jpg", "image/jpeg",
                EntityTyp.EVENT, event.getId(), AssetTyp.COVER);
        jdbc.execute("""
                create or replace function eventbild_commit_fehler() returns trigger
                language plpgsql as $$
                begin
                    raise exception 'commit test failure';
                end;
                $$;
                """);
        jdbc.execute("""
                create constraint trigger eventbild_commit_fehler
                after insert on medien_asset
                deferrable initially deferred
                for each row execute function eventbild_commit_fehler()
                """);

        try {
            assertThatThrownBy(() -> events.speichereBild(verein.getId(), event.getId(),
                    new MockMultipartFile("datei", "neu.png", "image/png", new byte[] {4, 5, 6})))
                    .isInstanceOf(RuntimeException.class);
        } finally {
            jdbc.execute("drop trigger if exists eventbild_commit_fehler on medien_asset");
            jdbc.execute("drop function if exists eventbild_commit_fehler()");
        }

        assertThat(medienAssetService.findeNachEntity(EntityTyp.EVENT, event.getId()))
                .extracting(MedienAsset::getId)
                .containsExactly(alt.getId());
        assertThat(storageService.ladeAlsResource(alt.getStoragePfad()).getContentAsByteArray())
                .containsExactly(1, 2, 3);
        try (var dateien = Files.list(Path.of(storageBasisPfad, "event", event.getId().toString()))) {
            assertThat(dateien.count()).isEqualTo(1);
        }
    }

    @Test
    void fehlgeschlagenerCommitBeimEntfernenLaesstBildUndDateiBestehen() throws Exception {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Event event = neuerAnlass(verein);
        MedienAsset bild = medienAssetService.speichereBytes(
                new byte[] {1, 2, 3}, "anlass.jpg", "image/jpeg",
                EntityTyp.EVENT, event.getId(), AssetTyp.COVER);
        installiereCommitFehlerBeimLoeschen();

        try {
            assertThatThrownBy(() -> events.loescheBild(verein.getId(), event.getId()))
                    .isInstanceOf(RuntimeException.class);
        } finally {
            entferneCommitFehlerBeimLoeschen();
        }

        assertThat(medienAssetService.findeNachId(bild.getId())).isPresent();
        assertThat(storageService.ladeAlsResource(bild.getStoragePfad()).getContentAsByteArray())
                .containsExactly(1, 2, 3);
    }

    @Test
    void fehlgeschlagenerCommitBeimAnlassLoeschenLaesstBildUndAnlassBestehen() throws Exception {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Event event = neuerAnlass(verein);
        MedienAsset bild = medienAssetService.speichereBytes(
                new byte[] {1, 2, 3}, "anlass.jpg", "image/jpeg",
                EntityTyp.EVENT, event.getId(), AssetTyp.COVER);
        installiereCommitFehlerBeimLoeschen();

        try {
            assertThatThrownBy(() -> events.loesche(verein.getId(), event.getId()))
                    .isInstanceOf(RuntimeException.class);
        } finally {
            entferneCommitFehlerBeimLoeschen();
        }

        assertThat(events.findeNachId(event.getId()).getId()).isEqualTo(event.getId());
        assertThat(medienAssetService.findeNachId(bild.getId())).isPresent();
        assertThat(storageService.ladeAlsResource(bild.getStoragePfad()).getContentAsByteArray())
                .containsExactly(1, 2, 3);
    }

    @Test
    void fehlgeschlagenerCommitBeimLoeschauftragLaesstAnlassbildUndAuftragOffen() throws Exception {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Event event = neuerAnlass(verein);
        MedienAsset bild = medienAssetService.speichereBytes(
                new byte[] {1, 2, 3}, "anlass.jpg", "image/jpeg",
                EntityTyp.EVENT, event.getId(), AssetTyp.COVER);
        UUID auftragId = UUID.randomUUID();
        jdbc.update("""
                insert into organisations_loeschauftrag (id, organisation_id, status, angefordert_am)
                values (?, ?, 'OFFEN', current_timestamp)
                """, auftragId, verein.getId());
        installiereCommitFehlerBeimLoeschen();

        try {
            assertThatThrownBy(() -> organisationsLoeschung.fuehreAus(auftragId))
                    .isInstanceOf(RuntimeException.class);
        } finally {
            entferneCommitFehlerBeimLoeschen();
        }

        assertThat(medienAssetService.findeNachId(bild.getId())).isPresent();
        assertThat(storageService.ladeAlsResource(bild.getStoragePfad()).getContentAsByteArray())
                .containsExactly(1, 2, 3);
        assertThat(jdbc.queryForObject(
                "select status from organisations_loeschauftrag where id = ?", String.class, auftragId))
                .isEqualTo("OFFEN");
    }

    @Test
    void kontaktGehtMitEinwilligungAnSponsorUndFremderVereinErhaelt404() throws Exception {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Organisation sponsor = neueOrganisation(OrgTyp.UNTERNEHMEN, OrgStatus.VERIFIED);
        sponsorArten.setzeArtAusPilot(sponsor.getId(), SponsorArt.MARKE);
        Organisation fremderVerein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Event event = neuerAnlass(verein);
        UUID engagementId = erstelleEngagement(sponsor, verein);
        var verwaltung = anlaesse.konfiguriere(
                verein.getId(), verein.getSlug(), event.getId(), true, "Beispielangebot", engagementId, false);

        MvcResult seite = mockMvc.perform(get("/a/{kurzlink}", verwaltung.kurzlink()))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(seite.getResponse().getHeader("Set-Cookie")).isNull();
        assertThat(((AnlassSeiteView) seite.getModelAndView().getModel()
                .get(ModelAttributeNames.ANLASS_SEITE_VIEW)).sponsorName()).isEqualTo(sponsor.getName());

        AnlassSeiteView angezeigteSeite = (AnlassSeiteView) seite.getModelAndView().getModel()
                .get(ModelAttributeNames.ANLASS_SEITE_VIEW);
        String csrfOhneEinwilligung = angezeigteSeite.kontaktCsrfToken();
        mockMvc.perform(post("/a/{kurzlink}/kontakt", verwaltung.kurzlink())
                        .param("anlassCsrf", csrfOhneEinwilligung)
                        .param("einwilligungsKennung", angezeigteSeite.einwilligungsKennung())
                        .param("vorname", "Beispiel")
                        .param("nachname", "Person")
                        .param("email", "kontakt@example.test")
                        .param("einwilligung", "false")
                        .with(request -> {
                            request.setRemoteAddr("198.51.100.32");
                            return request;
                        }))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject(
                "select count(*) from lead where bezug_id = ?", Integer.class, event.getId()))
                .isZero();

        MvcResult neueSeiteAntwort = mockMvc.perform(get("/a/{kurzlink}", verwaltung.kurzlink()))
                .andExpect(status().isOk())
                .andReturn();
        AnlassSeiteView neueSeite = (AnlassSeiteView) neueSeiteAntwort.getModelAndView().getModel()
                .get(ModelAttributeNames.ANLASS_SEITE_VIEW);
        MvcResult kontakt = mockMvc.perform(post("/a/{kurzlink}/kontakt", verwaltung.kurzlink())
                        .param("anlassCsrf", neueSeite.kontaktCsrfToken())
                        .param("einwilligungsKennung", neueSeite.einwilligungsKennung())
                        .param("vorname", "Beispiel")
                        .param("nachname", "Person")
                        .param("email", "kontakt@example.test")
                        .param("einwilligung", "true")
                        .with(request -> {
                            request.setRemoteAddr("198.51.100.33");
                            return request;
                        }))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(kontakt.getResponse().getHeader("Set-Cookie")).isNull();
        assertThat(jdbc.queryForObject(
                "select besitzende_organisation_id from lead where bezug_id = ?",
                UUID.class, event.getId())).isEqualTo(sponsor.getId());
        assertThat(jdbc.queryForObject(
                "select quelle from lead where bezug_id = ?", String.class, event.getId())).isEqualTo("ANLASS");
        assertThat(jdbc.queryForObject(
                "select count(*) from einwilligung where bezug_art = 'LEAD' and bezug_id in "
                        + "(select id from lead where bezug_id = ?)",
                Integer.class, event.getId())).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select wortlaut from einwilligung where bezug_art = 'LEAD' and bezug_id in "
                        + "(select id from lead where bezug_id = ?)",
                String.class, event.getId())).isEqualTo(neueSeite.einwilligungsWortlaut());

        mockMvc.perform(post("/organisationen/{slug}/events/{eventId}/anlass-seite", fremderVerein.getSlug(),
                        event.getId())
                        .with(user("fremd@example.test"))
                        .with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void kontaktGehtAnAgenturUndNenntNichtDieZugeordneteMarke() throws Exception {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Organisation marke = neueOrganisation(OrgTyp.UNTERNEHMEN, OrgStatus.VERIFIED);
        marke.setName("Beispielmarke");
        organisationen.saveAndFlush(marke);
        sponsorArten.setzeArtAusPilot(marke.getId(), SponsorArt.MARKE);
        Organisation agentur = neueOrganisation(OrgTyp.UNTERNEHMEN, OrgStatus.VERIFIED);
        agentur.setName("Beispielagentur");
        organisationen.saveAndFlush(agentur);
        sponsorArten.speichereProfil(agentur.getId(), SponsorArt.AGENTUR, marke.getId(), Set.of());
        Event event = neuerAnlass(verein);
        UUID engagementId = erstelleEngagement(agentur, verein);
        var verwaltung = anlaesse.konfiguriere(
                verein.getId(), verein.getSlug(), event.getId(), true, "Beispielangebot", engagementId, false);
        AnlassSeiteView seite = seitenView(verwaltung.kurzlink());

        assertThat(seite.einwilligungsWortlaut()).contains(agentur.getName()).doesNotContain(marke.getName());
        kontaktAbsenden(
                verwaltung.kurzlink(), seite, seite.einwilligungsKennung(),
                Locale.forLanguageTag("de-CH"), "198.51.100.40");

        assertThat(jdbc.queryForObject(
                "select besitzende_organisation_id from lead where bezug_id = ?", UUID.class, event.getId()))
                .isEqualTo(agentur.getId());
        assertThat(jdbc.queryForObject(
                "select wortlaut from einwilligung where bezug_art = 'LEAD' and bezug_id in "
                        + "(select id from lead where bezug_id = ?)",
                String.class, event.getId())).isEqualTo(seite.einwilligungsWortlaut());
    }

    @Test
    void engagementwechselZwischenAnzeigeUndAbsendenVerhindertKontaktAnAltePartnerin() throws Exception {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Organisation alterSponsor = neueOrganisation(OrgTyp.UNTERNEHMEN, OrgStatus.VERIFIED);
        Organisation neuePartnerin = neueOrganisation(OrgTyp.UNTERNEHMEN, OrgStatus.VERIFIED);
        neuePartnerin.setName("Beispielmarke");
        organisationen.saveAndFlush(neuePartnerin);
        Event event = neuerAnlass(verein);
        UUID altesEngagement = erstelleEngagement(alterSponsor, verein);
        UUID neuesEngagement = erstelleEngagement(neuePartnerin, verein);
        var verwaltung = anlaesse.konfiguriere(
                verein.getId(), verein.getSlug(), event.getId(), true, "Beispielangebot", altesEngagement, false);
        AnlassSeiteView angezeigteSeite = seitenView(verwaltung.kurzlink());
        assertThat(angezeigteSeite.einwilligungsWortlaut()).contains(alterSponsor.getName());

        anlaesse.konfiguriere(
                verein.getId(), verein.getSlug(), event.getId(), true, "Beispielangebot", neuesEngagement, false);
        AnlassSeiteView aktuelleSeite = seitenView(verwaltung.kurzlink());

        MvcResult antwort = kontaktAbsenden(
                verwaltung.kurzlink(), angezeigteSeite, angezeigteSeite.einwilligungsKennung(),
                Locale.forLanguageTag("de-CH"), "198.51.100.35");
        String html = antwort.getResponse().getContentAsString();
        assertThat(html)
                .contains("Der Empfänger oder Wortlaut hat sich geändert.", neuePartnerin.getName(),
                        "name=\"vorname\" value=\"Beispielkontakt\"", "name=\"nachname\" value=\"Beispielperson\"")
                .doesNotContain("checked=\"checked\"");
        assertThat(html).contains("name=\"einwilligungsKennung\"", aktuelleSeite.einwilligungsKennung());
        assertThat(jdbc.queryForObject(
                "select count(*) from lead where bezug_id = ?", Integer.class, event.getId())).isZero();
    }

    @Test
    void geaenderteEinwilligungWirdAuchBeiWeiterenFormularfehlernZurueckgesetzt() throws Exception {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Organisation alterSponsor = neueOrganisation(OrgTyp.UNTERNEHMEN, OrgStatus.VERIFIED);
        Organisation neuerSponsor = neueOrganisation(OrgTyp.UNTERNEHMEN, OrgStatus.VERIFIED);
        Event event = neuerAnlass(verein);
        UUID altesEngagement = erstelleEngagement(alterSponsor, verein);
        UUID neuesEngagement = erstelleEngagement(neuerSponsor, verein);
        var verwaltung = anlaesse.konfiguriere(
                verein.getId(), verein.getSlug(), event.getId(), true, "Beispielangebot", altesEngagement, false);
        AnlassSeiteView angezeigteSeite = seitenView(verwaltung.kurzlink());
        anlaesse.konfiguriere(
                verein.getId(), verein.getSlug(), event.getId(), true, "Beispielangebot", neuesEngagement, false);

        MvcResult antwort = mockMvc.perform(post("/a/{kurzlink}/kontakt", verwaltung.kurzlink())
                        .param("anlassCsrf", angezeigteSeite.kontaktCsrfToken())
                        .param("einwilligungsKennung", angezeigteSeite.einwilligungsKennung())
                        .param("vorname", "")
                        .param("nachname", "")
                        .param("email", "kontakt@example.test")
                        .param("einwilligung", "true")
                        .with(request -> {
                            request.setRemoteAddr("198.51.100.39");
                            return request;
                        }))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(antwort.getResponse().getContentAsString())
                .contains("Der Empfänger oder Wortlaut hat sich geändert.",
                        "name=\"email\" value=\"kontakt@example.test\"")
                .doesNotContain("checked=\"checked\"");
        assertThat(jdbc.queryForObject(
                "select count(*) from lead where bezug_id = ?", Integer.class, event.getId())).isZero();
    }

    @Test
    void geaenderteSpracheFehlendeOderGefalschteKennungVerhindernKontakt() throws Exception {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Organisation sponsor = neueOrganisation(OrgTyp.UNTERNEHMEN, OrgStatus.VERIFIED);
        Event event = neuerAnlass(verein);
        UUID engagementId = erstelleEngagement(sponsor, verein);
        var verwaltung = anlaesse.konfiguriere(
                verein.getId(), verein.getSlug(), event.getId(), true, "Beispielangebot", engagementId, false);

        AnlassSeiteView deutscheSeite = seitenView(verwaltung.kurzlink());
        MvcResult sprachwechsel = kontaktAbsenden(
                verwaltung.kurzlink(), deutscheSeite, deutscheSeite.einwilligungsKennung(),
                Locale.ENGLISH, "198.51.100.36");
        assertThat(sprachwechsel.getResponse().getContentAsString())
                .contains("The recipient or wording has changed.")
                .contains(sponsor.getName())
                .doesNotContain("checked=\"checked\"");

        for (String kennung : new String[]{null, "gefaelschte-kennung"}) {
            AnlassSeiteView seite = seitenView(verwaltung.kurzlink());
            MvcResult antwort = kontaktAbsenden(
                    verwaltung.kurzlink(), seite, kennung, Locale.forLanguageTag("de-CH"), "198.51.100.37");
            assertThat(antwort.getResponse().getContentAsString())
                    .contains("Der Empfänger oder Wortlaut hat sich geändert.")
                    .doesNotContain("checked=\"checked\"");
        }
        assertThat(jdbc.queryForObject(
                "select count(*) from lead where bezug_id = ?", Integer.class, event.getId())).isZero();
    }

    @Test
    void geaenderterSponsornameWirdNichtMitAltemWortlautGespeichert() throws Exception {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.VERIFIED);
        Organisation sponsor = neueOrganisation(OrgTyp.UNTERNEHMEN, OrgStatus.VERIFIED);
        Event event = neuerAnlass(verein);
        UUID engagementId = erstelleEngagement(sponsor, verein);
        var verwaltung = anlaesse.konfiguriere(
                verein.getId(), verein.getSlug(), event.getId(), true, "Beispielangebot", engagementId, false);
        AnlassSeiteView angezeigteSeite = seitenView(verwaltung.kurzlink());

        sponsor.setName("Geänderter Beispielsponsor");
        organisationen.saveAndFlush(sponsor);
        AnlassSeiteView aktuelleSeite = seitenView(verwaltung.kurzlink());

        MvcResult antwort = kontaktAbsenden(
                verwaltung.kurzlink(), angezeigteSeite, angezeigteSeite.einwilligungsKennung(),
                Locale.forLanguageTag("de-CH"), "198.51.100.38");
        assertThat(antwort.getResponse().getContentAsString())
                .contains("Der Empfänger oder Wortlaut hat sich geändert.", "Geänderter Beispielsponsor")
                .doesNotContain("checked=\"checked\"");
        assertThat(antwort.getResponse().getContentAsString())
                .contains("name=\"einwilligungsKennung\"", aktuelleSeite.einwilligungsKennung());
        assertThat(jdbc.queryForObject(
                "select count(*) from lead where bezug_id = ?", Integer.class, event.getId())).isZero();
    }

    @Test
    void ungepruefterVereinIstOeffentlichNichtSichtbar() throws Exception {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.PENDING);
        Event event = neuerAnlass(verein);
        var verwaltung = anlaesse.konfiguriere(
                verein.getId(), verein.getSlug(), event.getId(), true, "Beispielangebot", null, false);

        mockMvc.perform(get("/a/{kurzlink}", verwaltung.kurzlink())).andExpect(status().isNotFound());
    }

    private Organisation neueOrganisation(OrgTyp typ, OrgStatus status) {
        Organisation organisation = new Organisation();
        organisation.setName("Beispielorganisation " + UUID.randomUUID());
        organisation.setSlug("beispiel-" + UUID.randomUUID());
        organisation.setTyp(typ);
        organisation.setStatus(status);
        organisation.setBeispiel(true);
        if (typ == OrgTyp.VEREIN) {
            organisation.setBranche(Branche.SPORT);
        } else {
            organisation.setSponsorBranche(SponsorBranche.VERSICHERUNG);
        }
        return organisationen.saveAndFlush(organisation);
    }

    private Event neuerAnlass(Organisation verein) {
        return events.erstelle(
                verein.getId(), "Beispielanlass", null, "Beispielort",
                LocalDate.now().plusDays(5), null, null);
    }

    private Path macheStoragePfadNichtLoeschbar(String storagePfad) throws IOException {
        Path datei = Path.of(storageBasisPfad, storagePfad);
        Files.delete(datei);
        Files.createDirectory(datei);
        Path marker = datei.resolve("wird-nicht-geloescht");
        Files.writeString(marker, "Testdatei");
        return marker;
    }

    private void installiereCommitFehlerBeimLoeschen() {
        jdbc.execute("""
                create or replace function eventbild_delete_commit_fehler() returns trigger
                language plpgsql as $$
                begin
                    raise exception 'commit test failure';
                end;
                $$;
                """);
        jdbc.execute("""
                create constraint trigger eventbild_delete_commit_fehler
                after delete on medien_asset
                deferrable initially deferred
                for each row execute function eventbild_delete_commit_fehler()
                """);
    }

    private void entferneCommitFehlerBeimLoeschen() {
        jdbc.execute("drop trigger if exists eventbild_delete_commit_fehler on medien_asset");
        jdbc.execute("drop function if exists eventbild_delete_commit_fehler()");
    }

    private AnlassSeiteView seitenView(String kurzlink) throws Exception {
        MvcResult antwort = mockMvc.perform(get("/a/{kurzlink}", kurzlink)
                        .locale(Locale.forLanguageTag("de-CH")))
                .andExpect(status().isOk())
                .andReturn();
        return (AnlassSeiteView) antwort.getModelAndView().getModel()
                .get(ModelAttributeNames.ANLASS_SEITE_VIEW);
    }

    private MvcResult kontaktAbsenden(
            String kurzlink, AnlassSeiteView seite, String kennung, Locale sprache, String ip) throws Exception {
        var anfrage = post("/a/{kurzlink}/kontakt", kurzlink)
                .param("anlassCsrf", seite.kontaktCsrfToken())
                .param("vorname", "Beispielkontakt")
                .param("nachname", "Beispielperson")
                .param("email", "kontakt@example.test")
                .param("einwilligung", "true");
        if (Locale.ENGLISH.equals(sprache)) {
            anfrage.param("lang", "en");
        }
        if (kennung != null) {
            anfrage.param("einwilligungsKennung", kennung);
        }
        return mockMvc.perform(anfrage.with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                }))
                .andExpect(status().isOk())
                .andReturn();
    }

    private UUID erstelleEngagement(Organisation sponsor, Organisation verein) {
        Projekt projekt = new Projekt();
        projekt.setOrg(verein);
        projekt.setName("Beispielprojekt " + UUID.randomUUID());
        projekt.setSlug("projekt-" + UUID.randomUUID());
        projekt.setOrt("Beispielort");
        projekt.setSichtbarkeit(Sichtbarkeit.OEFFENTLICH);
        projekt.setStartDatum(LocalDate.now().minusDays(1));
        projekt.setEndDatum(LocalDate.now().plusDays(30));
        projekt = projekte.saveAndFlush(projekt);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setProjekt(projekt);
        paket.setName("Beispielpaket");
        paket.setPreisChf(new BigDecimal("100.00"));
        paket = pakete.saveAndFlush(paket);
        gegenleistungen.speichere(
                paket.getId(),
                List.of(new GegenleistungEingabe("stand", 50, "Beispielgäste", "Einmal pro Saison")));

        var anfrage = anfragen.erstelle(
                paket, sponsor, verein, "Beispielanfrage", "Beispielkontakt", "kontakt@example.test", null);
        anfragen.annehme(anfrage.getId(), "Beispielzusage");
        UUID engagementId = engagemente.findeIdsNachAnfragen(List.of(anfrage.getId())).get(anfrage.getId());
        jdbc.update("update engagement set veroeffentlicht = true where id = ?", engagementId);
        return engagementId;
    }
}
