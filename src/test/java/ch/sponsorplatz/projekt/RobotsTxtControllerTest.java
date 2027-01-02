package ch.sponsorplatz.projekt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.sponsorplatz.benutzer.SponsorplatzUserDetailsService;
import ch.sponsorplatz.shared.config.OeffentlichConfig;
import ch.sponsorplatz.shared.config.SecurityConfig;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = RobotsTxtController.class)
@Import({OeffentlichConfig.class, SecurityConfig.class})
@ActiveProfiles("dev")
class RobotsTxtControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SponsorplatzUserDetailsService userDetailsService;

    @Test
    @Tag("req-3.6")
    void nichtOeffentlichePlattformSperrtCrawlingOhneSitemap() throws Exception {
        String antwort = mockMvc.perform(get("/robots.txt"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/plain;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString();

        assertThat(antwort)
                .isEqualTo("User-agent: *\nDisallow: /\n")
                .doesNotContain("Sitemap:");
    }

    @Test
    @Tag("req-3.6")
    void robotsTxtIstNurPerGetOeffentlich() throws Exception {
        mockMvc.perform(head("/robots.txt"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/robots.txt").with(csrf()))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/robots.txt/weiterer-pfad"))
                .andExpect(status().is3xxRedirection());
    }
}
