package ch.sponsorplatz.e2e;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.organisation.VereinsSportart;
import ch.sponsorplatz.projekt.Event;
import ch.sponsorplatz.projekt.EventRepository;
import ch.sponsorplatz.projekt.EventService;
import ch.sponsorplatz.projekt.EntityTyp;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Und;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.mock.web.MockMultipartFile;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class VereinsprofilSteps {

    @Autowired private OrganisationRepository organisationen;
    @Autowired private AppUserRepository benutzer;
    @Autowired private MitgliedschaftService mitgliedschaften;
    @Autowired private EventRepository anlaesse;
    @Autowired private EventService eventService;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mockMvc;

    private String slug;
    private String editorEmail;
    private UUID organisationId;
    private UUID anlassId;
    private String profilHtml;

    @Angenommen("ein geprüfter Verein mit Bearbeitungsrecht besteht")
    public void gepruefterVereinMitBearbeitungsrechtBesteht() {
        Organisation verein = new Organisation();
        verein.setName("Beispielverein " + UUID.randomUUID());
        slug = "beispielverein-" + UUID.randomUUID();
        verein.setSlug(slug);
        verein.setTyp(OrgTyp.VEREIN);
        verein.setBranche(Branche.SPORT);
        verein.setStatus(OrgStatus.VERIFIED);
        organisationen.saveAndFlush(verein);
        organisationId = verein.getId();

        editorEmail = "verein-editor-" + UUID.randomUUID() + "@e2e.test";
        AppUser editor = new AppUser();
        editor.setEmail(editorEmail);
        editor.setAnzeigename("Beispiel Editor");
        editor.setPasswortHash("test-hash");
        benutzer.saveAndFlush(editor);
        mitgliedschaften.fuegeHinzu(organisationId, editor.getId(), Rolle.ORG_EDITOR, null);
    }

    @Wenn("ich Sportart, Mitgliederzahl und PLZ im Vereinsprofil speichere")
    public void speichereVereinsprofil() throws Exception {
        mockMvc.perform(post("/organisationen/{slug}", slug)
                        .with(user(editorEmail))
                        .with(csrf())
                        .param("typ", "VEREIN")
                        .param("name", "Beispielverein")
                        .param("slug", slug)
                        .param("branche", "SPORT")
                        .param("sportart", VereinsSportart.BALLSPORT.name())
                        .param("mitgliederzahl", "42")
                        .param("postleitzahl", "8001")
                        .param("ort", "Zürich"))
                .andExpect(status().is3xxRedirection());

        assertThat(jdbc.queryForObject("SELECT sportart FROM organisation WHERE id = ?",
                String.class, organisationId)).isEqualTo("BALLSPORT");
        assertThat(jdbc.queryForObject("SELECT mitgliederzahl FROM organisation WHERE id = ?",
                Integer.class, organisationId)).isEqualTo(42);
    }

    @Dann("zeigt das öffentliche Profil Sportart, Mitgliederzahl und die Region aus der PLZ")
    public void oeffentlichesProfilZeigtProfilUndRegion() throws Exception {
        profilHtml = mockMvc.perform(get("/vereine/{slug}", slug))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(profilHtml).contains("Ballsport", "42", "Pilot");
    }

    @Wenn("ich einen Anlass erfasse und ändere")
    public void erfasseUndAendereAnlass() throws Exception {
        mockMvc.perform(post("/organisationen/{slug}/events/speichern", slug)
                        .with(user(editorEmail))
                        .with(csrf())
                        .param("name", "Beispielanlass")
                        .param("datum", LocalDate.now().minusDays(1).toString())
                        .param("ort", "Zürich"))
                .andExpect(status().is3xxRedirection());
        Event anlass = anlaesse.findByOrgIdOrderByDatumAsc(organisationId).getFirst();
        anlassId = anlass.getId();
    }

    @Dann("ist der vergangene Anlass markiert und der nächste Anlass öffentlich sichtbar")
    public void anlassWirdAngezeigt() throws Exception {
        MvcResult liste = mockMvc.perform(get("/organisationen/{slug}/events", slug)
                        .with(user(editorEmail)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(liste.getResponse().getContentAsString()).contains("Vergangen");

        mockMvc.perform(post("/organisationen/{slug}/events/{eventId}/speichern", slug, anlassId)
                        .with(user(editorEmail))
                        .with(csrf())
                        .param("name", "Nächster Beispielanlass")
                        .param("datum", LocalDate.now().plusDays(10).toString())
                        .param("ort", "Zürich"))
                .andExpect(status().is3xxRedirection());
        String html = mockMvc.perform(get("/vereine/{slug}", slug))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("Nächster Beispielanlass", "Zürich");
    }

    @Und("ich lösche den Anlass erst nach einer Bestätigung")
    public void loescheAnlassMitBestaetigung() throws Exception {
        mockMvc.perform(get("/organisationen/{slug}/events/{eventId}/loeschen", slug, anlassId)
                        .with(user(editorEmail)))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .contains("Nächster Beispielanlass"));
        assertThat(anlaesse.findById(anlassId)).isPresent();

        mockMvc.perform(post("/organisationen/{slug}/events/{eventId}/loeschen", slug, anlassId)
                        .with(user(editorEmail))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(anlaesse.findById(anlassId)).isEmpty();
    }

    @Wenn("ich dem Anlass ein Bild hochlade")
    public void ladeAnlassbildHoch() throws Exception {
        Event anlass = eventService.erstelle(
                organisationId, "Bildanlass", null, "Zürich", LocalDate.now().plusDays(10), null, null);
        anlassId = anlass.getId();
        mockMvc.perform(multipart("/organisationen/{slug}/events/{eventId}/bild", slug, anlassId)
                        .file(new MockMultipartFile("datei", "anlass.jpg", "image/jpeg", new byte[] {1, 2, 3}))
                        .with(user(editorEmail))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(result -> assertThat(result.getResponse().getRedirectedUrl())
                        .isEqualTo("/organisationen/" + slug + "/events/" + anlassId + "/bearbeiten"));
    }

    @Dann("wird das Anlassbild auf dem Dashboard angezeigt und für das Vereinsmitglied ausgeliefert")
    public void anlassbildWirdImDashboardUndAusgeliefert() throws Exception {
        UUID bildId = jdbc.queryForObject(
                "select id from medien_asset where entity_typ = ? and entity_id = ? and asset_typ = ?",
                UUID.class, EntityTyp.EVENT.name(), anlassId, "COVER");
        String dashboard = mockMvc.perform(get("/dashboard").with(user(editorEmail)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(dashboard).contains("/medien/" + bildId, "loading=\"lazy\"", "alt=\"\"");

        mockMvc.perform(get("/medien/{id}", bildId).with(user(editorEmail)))
                .andExpect(status().isOk());
    }

    @Wenn("ich einen Anlass ohne Bild für das Dashboard erfasse")
    public void erfasseAnlassOhneBild() {
        Event anlass = eventService.erstelle(
                organisationId, "Anlass ohne Bild", null, "Zürich", LocalDate.now().plusDays(10), null, null);
        anlassId = anlass.getId();
    }

    @Dann("sehe ich die neutrale Anlasskachel auf dem Dashboard")
    public void neutraleAnlasskachelWirdAngezeigt() throws Exception {
        String dashboard = mockMvc.perform(get("/dashboard").with(user(editorEmail)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(dashboard).contains("Anlass ohne Bild", "dash-event-placeholder");
    }

    @Und("ein Mitglied ohne Bearbeitungsrecht darf keinen Anlass ändern")
    public void fremdesMitgliedDarfAnlassNichtAendern() throws Exception {
        String fremdeEmail = "fremdes-mitglied-" + UUID.randomUUID() + "@e2e.test";
        AppUser fremdesMitglied = new AppUser();
        fremdesMitglied.setEmail(fremdeEmail);
        fremdesMitglied.setAnzeigename("Beispiel Mitglied");
        fremdesMitglied.setPasswortHash("test-hash");
        benutzer.saveAndFlush(fremdesMitglied);
        mitgliedschaften.fuegeHinzu(organisationId, fremdesMitglied.getId(), Rolle.ORG_VIEWER, null);
        Event anlass = new Event();
        anlass.setOrg(organisationen.findById(organisationId).orElseThrow());
        anlass.setName("Beispielanlass");
        anlass.setSlug("beispielanlass-" + UUID.randomUUID());
        anlass.setDatum(LocalDate.now().plusDays(1));
        anlass.setOrt("Zürich");
        anlass = anlaesse.saveAndFlush(anlass);

        mockMvc.perform(post("/organisationen/{slug}/events/{eventId}/speichern", slug, anlass.getId())
                        .with(user(fremdeEmail))
                        .with(csrf())
                        .param("name", "Unberechtigter Anlass")
                        .param("datum", LocalDate.now().plusDays(2).toString())
                        .param("ort", "Zürich"))
                .andExpect(status().isForbidden());
    }
}
