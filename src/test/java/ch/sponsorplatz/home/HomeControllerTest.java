package ch.sponsorplatz.home;

import ch.sponsorplatz.engagement.EngagementService;
import ch.sponsorplatz.engagement.EngagementView;
import ch.sponsorplatz.engagement.StartseitenTeaser;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.Kanton;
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
@Import(SecurityConfig.class)
@ActiveProfiles("dev")
class HomeControllerTest {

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

        String hero = abschnitt(html, "<section class=\"public-hero\"");
        assertThat(hero)
                .contains("Fokussiert auf Sport und Gesundheit.")
                .doesNotContain("Bewegung und Reha", "href=\"/registrieren\"", "href=\"/kontakt\"");
        assertThat(html)
                .doesNotContain("Vier Akteure", "Fokusthema", "Balance")
                .contains("Sponsoring anfragen");
        String akteure = abschnitt(html, "<section class=\"home-section\" aria-labelledby=\"akteure-titel\">");
        assertThat(akteure)
                .contains("Verein", "Marke / Firma",
                        "Sponsoring-Teams und ihre Agenturen finden passende Vereine und prüfen Anfragen in einem gemeinsamen Ablauf.",
                        "Versicherte")
                .doesNotContain(">Sponsoring-Team<", ">Agentur<");
        assertThat(akteure.split("class=\"home-akteur\"", -1)).hasSize(4);
        assertThat(akteure.indexOf("Verein"))
                .isLessThan(akteure.indexOf("Marke / Firma"));
        assertThat(akteure.indexOf("Marke / Firma"))
                .isLessThan(akteure.indexOf("Versicherte"));
        assertThat(abschnitt(html, "<section class=\"home-cta-band\""))
                .contains("Sponsoring anfragen", "href=\"/registrieren\"", "href=\"/kontakt\"",
                        "Du willst Pilot-Verein werden?");
    }

    @Test
    @WithMockUser
    void angemeldetePersonSiehtMarktplatzKnopfImHero() throws Exception {
        when(engagementService.findeStartseitenEngagements(any(), anyInt()))
                .thenReturn(new StartseitenTeaser(List.of(), List.of(), null, false));

        String html = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String hero = abschnitt(html, "<section class=\"public-hero\"");
        assertThat(hero)
                .contains("href=\"/marktplatz\"", "Marktplatz entdecken")
                .doesNotContain("href=\"/registrieren\"", "href=\"/kontakt\"");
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
            .andExpect(content().string(containsString("pe-grid")))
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

        assertThat(html).contains("class=\"pe-cover\"", "src=\"/medien/cover-1\"", "loading=\"lazy\"", "alt=\"\"");
    }

    @Test
    void engagementTeaserOhneTitelbildRendertKeinBild() throws Exception {
        EngagementView engagement = engagementMitTitelbild(null);
        when(engagementService.findeStartseitenEngagements(any(), anyInt()))
                .thenReturn(new StartseitenTeaser(List.of(engagement), List.of(), null, true));

        String html = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).doesNotContain("class=\"pe-cover\"");
    }

    private EngagementView engagementMitTitelbild(String coverUrl) {
        return new EngagementView(UUID.randomUUID(), "Muster Versicherung", "muster-versicherung",
                "FC Beispiel", "fc-beispiel", Branche.SPORT, null, "Sommerfest", "sommerfest", coverUrl, "Gold",
                "Zürich", Kanton.ZH, Instant.now());
    }

    private String abschnitt(String html, String startTag) {
        int start = html.indexOf(startTag);
        assertThat(start).isGreaterThanOrEqualTo(0);
        int ende = html.indexOf("</section>", start);
        assertThat(ende).isGreaterThan(start);
        return html.substring(start, ende);
    }
}
