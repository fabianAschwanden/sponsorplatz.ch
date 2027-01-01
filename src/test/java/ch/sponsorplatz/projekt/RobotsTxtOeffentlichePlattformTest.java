package ch.sponsorplatz.projekt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.sponsorplatz.benutzer.SponsorplatzUserDetailsService;
import ch.sponsorplatz.shared.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = RobotsTxtController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("prod")
@TestPropertySource(properties = {
    "sponsorplatz.oeffentlich=true",
    "sponsorplatz.basis-url=https://example.test/",
    "sponsorplatz.betreiber.name=Beispiel",
    "sponsorplatz.betreiber.anschrift=Beispielweg 1"
})
class RobotsTxtOeffentlichePlattformTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SponsorplatzUserDetailsService userDetailsService;

    @Test
    @Tag("req-3.6")
    void oeffentlichePlattformErlaubtOeffentlicheSeitenUndNenntSitemap() throws Exception {
        String antwort = mockMvc.perform(get("/robots.txt"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/plain;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString();

        assertThat(antwort)
                .contains("User-agent: *", "Allow: /", "Disallow: /dashboard", "Disallow: /admin",
                        "Disallow: /marktplatz", "Disallow: /paketsuche",
                        "Disallow: /organisationen", "Allow: /organisationen/*/engagements",
                        "Sitemap: https://example.test/sitemap.xml")
                .doesNotContain("Disallow: /kunde", "Disallow: /v/", "Disallow: /a/");
    }
}
