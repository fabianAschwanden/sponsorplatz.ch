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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = HomeController.class)
@Import({SecurityConfig.class, LocaleConfig.class})
@ActiveProfiles("dev")
class HomeControllerTest {

    private static final Pattern EXTERNE_RESSOURCE =
            Pattern.compile("(?i)<(?:link|script)\\b[^>]+(?:href|src)\\s*=\\s*[\"']\\s*(?:https?:)?//");
    private static final Pattern SPONSOR_ANMELDUNG =
            Pattern.compile("href=\"/\\?rolle=sponsor#anmelden\"");
    private static final Pattern SPONSORROLLE_VORGEWAEHLT =
            Pattern.compile("(?s)<input type=\"radio\" name=\"rolle-auswahl\" value=\"SPONSOR\"[^>]*checked=\"checked\"");

    @Autowired MockMvc mockMvc;
    @MockitoBean EngagementService engagementService;

    @Test
    void startseiteZeigtNurVereinsinhalteUndEinenAnmeldeort() throws Exception {
        ohneEngagements();

        String html = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("home/index"))
                .andExpect(model().attribute("aktiveSeite", "home"))
                .andExpect(model().attributeExists("featuredEngagements", "teaserVorhanden"))
                .andReturn().getResponse().getContentAsString();

        String hero = abschnitt(html, "<section class=\"hero\"", "</section>");
        assertThat(html.split("<form\\b", -1)).hasSize(2);
        assertThat(html.split("href=\"#anmelden\"", -1)).hasSize(2);
        assertThat(html).contains("action=\"/pilot\"", "method=\"post\"", "name=\"einwilligung\"",
                        "name=\"homepage\"", "name=\"_csrf\"", "name=\"rolle\"")
                .doesNotContain("id=\"sponsoren\"", "class=\"search-demo\"", "href=\"/?rolle=",
                        "Turnier-Partner", "teaserKanton");
        assertThat(hero).contains("Sponsoren finden eure Pakete", "Verein")
                .doesNotContain("name=\"rolle-auswahl\"", "quickstart", "Sponsoren aus Sport und Gesundheit");
        assertThat(EXTERNE_RESSOURCE.matcher(html).find()).isFalse();
    }

    @Test
    void sponsorenSeiteIstOeffentlichUndEnthaeltNurDenEinenAnmeldelink() throws Exception {
        String html = mockMvc.perform(get("/sponsoren"))
                .andExpect(status().isOk())
                .andExpect(view().name("home/sponsoren"))
                .andExpect(model().attribute("aktiveSeite", "sponsoren"))
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("id=\"sponsoren\"", "Beispielsuche", "Wirkung im Cockpit",
                        "Pilotplatz als Sponsor anfragen")
                .doesNotContain("<form", "href=\"#anmelden\"");
        assertThat(SPONSOR_ANMELDUNG.matcher(html).results().count()).isEqualTo(1);
        assertThat(EXTERNE_RESSOURCE.matcher(html).find()).isFalse();
    }

    @Test
    void sponsorrolleWirdAusDerUrlImPilotformularVorgewaehlt() throws Exception {
        ohneEngagements();

        String html = mockMvc.perform(get("/").param("rolle", "sponsor"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("name=\"rolle\" value=\"SPONSOR\"");
        assertThat(SPONSORROLLE_VORGEWAEHLT.matcher(html).find()).isTrue();
    }

    @Test
    void startseiteRendertUebersetzt() throws Exception {
        ohneEngagements();

        mockMvc.perform(get("/").param("lang", "fr"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("De bons partenariats")));
    }

    @Test
    @WithMockUser
    void angemeldetePersonSiehtMarktplatzImKopf() throws Exception {
        ohneEngagements();

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("href=\"/marktplatz\"")));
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

    private void ohneEngagements() {
        when(engagementService.findeStartseitenEngagements(any(), anyInt()))
                .thenReturn(new StartseitenTeaser(List.of(), List.of(), null, false));
    }

    private String abschnitt(String html, String start, String ende) {
        int beginn = html.indexOf(start);
        assertThat(beginn).as("Abschnitt beginnt mit %s", start).isGreaterThanOrEqualTo(0);
        int schluss = html.indexOf(ende, beginn);
        assertThat(schluss).as("Abschnitt endet mit %s", ende).isGreaterThan(beginn);
        return html.substring(beginn, schluss);
    }

    private EngagementView engagementMitTitelbild(String coverUrl) {
        return new EngagementView(UUID.randomUUID(), "Beispielpartner", "beispielpartner",
                "FC Beispiel", "fc-beispiel", Branche.SPORT, null, "Sommerfest", "sommerfest", coverUrl, "Gold",
                "Zürich", Kanton.ZH, Instant.now());
    }
}
