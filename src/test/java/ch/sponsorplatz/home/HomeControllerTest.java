package ch.sponsorplatz.home;

import ch.sponsorplatz.engagement.EngagementService;
import ch.sponsorplatz.engagement.EngagementView;
import ch.sponsorplatz.engagement.StartseitenTeaser;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.Kanton;
import ch.sponsorplatz.shared.config.LocaleConfig;
import ch.sponsorplatz.shared.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * SP-02/SP-03: Startseite rendert + zeigt den Engagement-Teaser mit Kanton-Auswahl.
 */
@WebMvcTest(controllers = HomeController.class)
@Import({SecurityConfig.class, LocaleConfig.class})
@ActiveProfiles("dev")
class HomeControllerTest {

    private static final Pattern EXTERNE_RESSOURCE =
            Pattern.compile("(?i)<(?:link|script)\\b[^>]+(?:href|src)\\s*=\\s*[\"']\\s*(?:https?:)?//");

    @Autowired MockMvc mockMvc;
    @MockitoBean EngagementService engagementService;

    @Test
    void rootGibtIndexZurueck() throws Exception {
        when(engagementService.findeStartseitenEngagements(any(), anyInt()))
                .thenReturn(new StartseitenTeaser(List.of(), List.of(), null, false));

        String html = mockMvc.perform(get("/"))
            .andExpect(status().isOk())
            .andExpect(view().name("home/index"))
            .andExpect(model().attribute("aktiveSeite", "home"))
            .andExpect(model().attributeExists("featuredEngagements", "teaserKantone", "teaserVorhanden"))
            .andReturn().getResponse().getContentAsString();

        assertThat(html)
                .contains("id=\"vereine\"", "id=\"baukasten\"", "id=\"ablauf\"", "id=\"sponsoren\"",
                        "id=\"mitglieder\"", "id=\"pilot\"", "id=\"datenschutz\"", "id=\"anmelden\"",
                        "id=\"fragen\"", "id=\"los\"", "id=\"datenschutzerklaerung\"")
                .contains("action=\"/pilot\"", "method=\"post\"", "name=\"einwilligung\"",
                        "name=\"homepage\"", "name=\"_csrf\"", "name=\"rolle\"")
                .contains("Beispielsuche", "2 aktive", "Vorteilsseite", "Suche und Anfragen",
                        "Cockpit und Anlass-Seiten")
                .contains("Wir sind ein Verein", "Wir sponsern",
                        "data-quickstart-role=\"verein\"", "data-quickstart-role=\"sponsor\"")
                .contains("name=\"paketname\"", "name=\"gegenleistungen\"",
                        "name=\"mitgliederzahl\"", "name=\"naechsterAnlass\"", "name=\"interessen\"",
                        "name=\"zielgruppe\"", "name=\"marktgebiet\"", "name=\"programme\"", "name=\"uid\"",
                        "name=\"funktion\"", "name=\"telefon\"", "name=\"updates\"")
                .doesNotContain("id=\"engagements\"", "signup.php");
        assertThat(EXTERNE_RESSOURCE.matcher(html).find()).isFalse();
        assertThat(html.indexOf("id=\"top\"")).isLessThan(html.indexOf("class=\"language-switch"));
        assertThat(html).contains("src=\"/js/farbschema.js\"", "src=\"/js/startseite.js\"",
                "href=\"/css/hallenboden.css\"", "href=\"/css/startseite.css\"");
    }

    @Test
    void faqFragenStehenInVorlagenreihenfolge() throws Exception {
        when(engagementService.findeStartseitenEngagements(any(), anyInt()))
                .thenReturn(new StartseitenTeaser(List.of(), List.of(), null, false));

        String html = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<String> fragen = List.of(
                "Was kostet Sponsorplatz?",
                "Ist Sponsorplatz schon fertig?",
                "Welche Vereine passen auf Sponsorplatz?",
                "Wer kann als Sponsor mitmachen?",
                "Was prüft ihr bei der Anmeldung?",
                "Unser Verein hat keine UID. Geht das trotzdem?",
                "Muss das der ganze Vorstand entscheiden?",
                "Gehen wir mit der Anmeldung eine Verpflichtung ein?",
                "Was heisst aktiv und passiv?",
                "Wem gehören die Kontakte aus QR-Kampagnen?",
                "Ersetzt Sponsorplatz das persönliche Gespräch?",
                "Sind die Programme der Versicherungspartnerin direkt angebunden?",
                "Ist unsere Region schon im Pilot?",
                "Wer steht hinter Sponsorplatz?");
        int vorherigePosition = -1;
        for (String frage : fragen) {
            int position = html.indexOf(frage);
            assertThat(position).as("FAQ-Frage «%s» in Vorlagenreihenfolge", frage)
                    .isGreaterThan(vorherigePosition);
            vorherigePosition = position;
        }
    }

    @Test
    @WithMockUser
    void angemeldetePersonSiehtMarktplatzImKopf() throws Exception {
        when(engagementService.findeStartseitenEngagements(any(), anyInt()))
                .thenReturn(new StartseitenTeaser(List.of(), List.of(), null, false));

        String html = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("class=\"site-nav\"", "href=\"/marktplatz\"", "Marktplatz");
    }

    @Test
    void rolleUndNameDerSchnellanmeldungWerdenVorausgewaehlt() throws Exception {
        when(engagementService.findeStartseitenEngagements(any(), anyInt()))
                .thenReturn(new StartseitenTeaser(List.of(), List.of(), null, false));

        String html = mockMvc.perform(get("/").param("rolle", "sponsor").param("name", "Beispiel Partner"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("value=\"SPONSOR\"", "value=\"Beispiel Partner\"",
                "name=\"sponsorArt\"", "Sponsor-Art", "href=\"/?rolle=sponsor#anmelden\"");
    }

    @Test
    void vereinsrolleKannMitDerStartseiteVorbelegtWerden() throws Exception {
        when(engagementService.findeStartseitenEngagements(any(), anyInt()))
                .thenReturn(new StartseitenTeaser(List.of(), List.of(), null, false));

        String html = mockMvc.perform(get("/").param("rolle", "verein"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("value=\"VEREIN\"", "name=\"bereich\"",
                "href=\"/?rolle=verein#anmelden\"");
    }

    @Test
    void startseiteWirdInWeiterenSprachenGerendert() throws Exception {
        when(engagementService.findeStartseitenEngagements(any(), anyInt()))
                .thenReturn(new StartseitenTeaser(List.of(), List.of(), null, false));

        String html = mockMvc.perform(get("/").param("lang", "fr"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("Moins de lettres de sollicitation", "Association fictive",
                "Rechercher par région");
    }

    /** SP-03: Engagement-Teaser rendert mit Verein-Karte, Kanton-Auswahl + Link ins Marken-Schaufenster. */
    @Test
    void engagementTeaserRendert() throws Exception {
        EngagementView ev = new EngagementView(UUID.randomUUID(), "Muster Versicherung", "muster-versicherung",
                "FC Beispiel", "fc-beispiel", Branche.SPORT, null, "Sommerfest", "sommerfest", null, "Gold",
                "Zürich", Kanton.ZH, Instant.now());
        when(engagementService.findeStartseitenEngagements(any(), anyInt()))
                .thenReturn(new StartseitenTeaser(List.of(ev), List.of(Kanton.ZH), null, true));

        mockMvc.perform(get("/"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("home-eng-kanton")))   // Kanton-Auswahlbox
            .andExpect(content().string(containsString("engagement-grid")))
            .andExpect(content().string(containsString("FC Beispiel")))
            .andExpect(content().string(containsString("/marken/muster-versicherung/engagements")));
    }

    @Test
    void engagementTeaserRendertTitelbild() throws Exception {
        EngagementView engagement = engagementMitTitelbild("/medien/cover-1");
        when(engagementService.findeStartseitenEngagements(any(), anyInt()))
                .thenReturn(new StartseitenTeaser(List.of(engagement), List.of(), null, true));

        String html = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("class=\"engagement-cover\"", "src=\"/medien/cover-1\"",
                "loading=\"lazy\"", "alt=\"\"");
    }

    @Test
    void engagementTeaserOhneTitelbildRendertKeinBild() throws Exception {
        EngagementView engagement = engagementMitTitelbild(null);
        when(engagementService.findeStartseitenEngagements(any(), anyInt()))
                .thenReturn(new StartseitenTeaser(List.of(engagement), List.of(), null, true));

        String html = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).doesNotContain("class=\"engagement-cover\"");
    }

    private EngagementView engagementMitTitelbild(String coverUrl) {
        return new EngagementView(UUID.randomUUID(), "Muster Versicherung", "muster-versicherung",
                "FC Beispiel", "fc-beispiel", Branche.SPORT, null, "Sommerfest", "sommerfest", coverUrl, "Gold",
                "Zürich", Kanton.ZH, Instant.now());
    }

}
