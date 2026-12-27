package ch.sponsorplatz.e2e;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

public class PilotAnfrageImportSteps {

    private static final Pattern VORSCHAU_ID =
            Pattern.compile("name=\"vorschauId\" value=\"([a-f0-9-]+)\"");
    @Autowired private E2EContext ctx;
    @Autowired private AppUserRepository benutzer;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Angenommen("ich bin als Plattform-Admin angemeldet")
    public void adminIstAngemeldet() {
        String email = "pilot-import-" + UUID.randomUUID().toString().substring(0, 8) + "@example.org";
        AppUser admin = new AppUser();
        admin.setEmail(email);
        admin.setAnzeigename("Beispiel Admin");
        admin.setPasswortHash("test-hash");
        admin.setPlatformRolle(PlatformRolle.PLATFORM_ADMIN);
        admin.setEmailVerifiziert(true);
        benutzer.saveAndFlush(admin);
        ctx.getDaten().put("pilotImportAdminEmail", email);
        ctx.getDaten().put("pilotImportQuellId", UUID.randomUUID().toString().substring(0, 8));
        ctx.getDaten().put("pilotImportEmail", "kontakt-" + UUID.randomUUID().toString().substring(0, 8)
                + "@example.org");
    }

    @Wenn("ich eine Beispiel-JSON-Datei zur Vorschau hochlade")
    public void ladeJsonZurVorschau() throws Exception {
        String quellId = ctx.daten("pilotImportQuellId");
        String email = ctx.daten("pilotImportEmail");
        byte[] inhalt = objectMapper.writeValueAsBytes(new Object[] {Map.ofEntries(
                Map.entry("id", quellId),
                Map.entry("erstellt_am", "2026-12-01 10:15:30"),
                Map.entry("rolle", "verein"),
                Map.entry("organisation", "Beispielverein Import"),
                Map.entry("plz", "8000"),
                Map.entry("ort", "Beispielort"),
                Map.entry("kontakt_name", "Beispiel Kontakt"),
                Map.entry("email", email),
                Map.entry("updates", "0"),
                Map.entry("einwilligung_am", "2026-12-01 10:16:00"),
                Map.entry("einwilligung_text", "Beispielwortlaut"),
                Map.entry("daten", "{\"organisation\":{\"bereich\":\"BALLSPORT\"}}"))});
        MockMultipartFile datei =
                new MockMultipartFile("datei", "anmeldungen.json", "application/json", inhalt);
        MvcResult result = mockMvc.perform(multipart("/admin/pilot-anfragen/import/pruefen")
                        .file(datei)
                        .with(user(ctx.<String>daten("pilotImportAdminEmail")).roles("PLATFORM_ADMIN"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("pilotanfrage/admin-import"))
                .andReturn();

        String html = result.getResponse().getContentAsString();
        Matcher matcher = VORSCHAU_ID.matcher(html);
        assertThat(matcher.find()).isTrue();
        ctx.getDaten().put("pilotImportVorschauId", matcher.group(1));
        ctx.getDaten().put("pilotImportSession", (MockHttpSession) result.getRequest().getSession(false));
        ctx.getDaten().put("pilotImportVorschauHtml", html);
    }

    @Dann("zeigt die Vorschau eine neue Anmeldung ohne Kontaktangaben")
    public void pruefeVorschau() {
        String html = ctx.daten("pilotImportVorschauHtml");
        assertThat(html).contains("Vorschau", "1");
        assertThat(html).doesNotContain(ctx.<String>daten("pilotImportEmail"), "Beispiel Kontakt");
    }

    @Wenn("ich die Anmeldung übernehme")
    public void uebernehmeAnmeldung() throws Exception {
        MvcResult result = mockMvc.perform(post("/admin/pilot-anfragen/import/uebernehmen")
                        .session(ctx.daten("pilotImportSession"))
                        .param("vorschauId", ctx.<String>daten("pilotImportVorschauId"))
                        .with(user(ctx.<String>daten("pilotImportAdminEmail")).roles("PLATFORM_ADMIN"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        MvcResult liste = mockMvc.perform(get("/admin/pilot-anfragen")
                        .session((MockHttpSession) result.getRequest().getSession(false))
                        .with(user(ctx.<String>daten("pilotImportAdminEmail")).roles("PLATFORM_ADMIN")))
                .andExpect(status().isOk())
                .andReturn();
        ctx.getDaten().put("pilotImportListenHtml", liste.getResponse().getContentAsString());
    }

    @Dann("erscheint die Pilot-Anfrage mit Herkunft in der Verwaltungsliste")
    public void pruefeHerkunftInListe() {
        String html = ctx.daten("pilotImportListenHtml");
        String quellId = ctx.daten("pilotImportQuellId");
        assertThat(html).contains("Beispielverein Import", "Import: HOSTPOINT");
        assertThat(jdbc.queryForObject(
                "select herkunft from pilot_anfrage where herkunft_id = ?", String.class, quellId))
                .isEqualTo("HOSTPOINT");
    }
}
