package ch.sponsorplatz.home;

import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@Import({OeffentlicheTestController.class, OeffentlicheTestSecurityConfig.class})
class OeffentlicheSeitenRessourcenTest {

    private static final Pattern EXTERNE_HTML_RESSOURCE =
            Pattern.compile("(?i)<(?:link|script)\\b[^>]+(?:href|src)\\s*=\\s*[\"']\\s*(?:https?:)?//");
    private static final Pattern EXTERNE_CSS_RESSOURCE =
            Pattern.compile("(?i)(?:@import\\s+(?:url\\()?\\s*[\"']?|url\\(\\s*[\"']?)(?:https?:)?//");
    private static final Pattern EXTERNE_JS_RESSOURCE =
            Pattern.compile("(?i)(?:fetch\\s*\\(\\s*|import\\s*\\(\\s*|src\\s*=\\s*[\"'])\\s*(?:https?:)?//");

    private static final List<String> SCHRIFTEN = List.of(
            "barlow-400-latin.woff2",
            "barlow-400-latin-ext.woff2",
            "barlow-400-italic-latin.woff2",
            "barlow-400-italic-latin-ext.woff2",
            "barlow-600-latin.woff2",
            "barlow-600-latin-ext.woff2",
            "barlow-700-latin.woff2",
            "barlow-700-latin-ext.woff2",
            "barlow-condensed-600-latin.woff2",
            "barlow-condensed-600-latin-ext.woff2",
            "barlow-condensed-700-latin.woff2",
            "barlow-condensed-700-latin-ext.woff2");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestRestTemplate restTemplate;

    @LocalServerPort
    private int port;

    @Test
    void fragmentStylesheetUndSkriptNutzenNurLokaleAdressen() throws Exception {
        String html = mockMvc.perform(get("/__test/oeffentlich"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String css = new ClassPathResource("static/css/hallenboden.css")
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        String skript = new ClassPathResource("static/js/farbschema.js")
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

        assertThat(html).contains("/css/hallenboden.css", "/js/farbschema.js");
        assertThat(EXTERNE_HTML_RESSOURCE.matcher(html).find()).isFalse();
        assertThat(EXTERNE_CSS_RESSOURCE.matcher(css).find()).isFalse();
        assertThat(EXTERNE_JS_RESSOURCE.matcher(skript).find()).isFalse();

        mockMvc.perform(get("/css/hallenboden.css"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.parseMediaType("text/css")));
        mockMvc.perform(get("/js/farbschema.js"))
                .andExpect(status().isOk());
    }

    @Test
    void startseiteLaedtIhrStylesheetUndSkriptLokal() throws Exception {
        String html = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String css = new ClassPathResource("static/css/startseite.css")
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        String skript = new ClassPathResource("static/js/startseite.js")
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

        assertThat(html).contains("/css/startseite.css", "/js/startseite.js");
        assertThat(EXTERNE_HTML_RESSOURCE.matcher(html).find()).isFalse();
        assertThat(EXTERNE_CSS_RESSOURCE.matcher(css).find()).isFalse();
        assertThat(EXTERNE_JS_RESSOURCE.matcher(skript).find()).isFalse();
        mockMvc.perform(get("/css/startseite.css"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.parseMediaType("text/css")));
        mockMvc.perform(get("/js/startseite.js"))
                .andExpect(status().isOk());
    }

    @Test
    void schriftdateienSindOhneAnmeldungAlsWoff2Erreichbar() throws Exception {
        for (String schrift : SCHRIFTEN) {
            mockMvc.perform(get("/fonts/barlow/{schrift}", schrift))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.parseMediaType("font/woff2")))
                    .andExpect(result -> assertThat(result.getResponse().getContentAsByteArray()).isNotEmpty());
        }
    }

    @Test
    void erklaervideoIstOhneAnmeldungMitByteBereichenErreichbar() throws Exception {
        String pfad = "/video/sponsorplatz-erklaert-16x9.mp4";
        var video = mockMvc.perform(get(pfad))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.parseMediaType("video/mp4")))
                .andReturn().getResponse();
        assertThat(video.getContentAsByteArray()).isNotEmpty();

        var bereich = mockMvc.perform(get(pfad).header("Range", "bytes=0-99"))
                .andExpect(status().isPartialContent())
                .andReturn().getResponse();
        assertThat(bereich.getContentAsByteArray()).hasSize(100);
        assertThat(bereich.getHeader("Content-Range")).startsWith("bytes 0-99/");
    }

    @Test
    void hilfeseitenvideoUntertitelUndFusszeilenlinkSindOeffentlichErreichbar() throws Exception {
        String pfad = "/video/sponsorplatz-demo-16x9.mp4";
        String html = mockMvc.perform(get("/so-funktioniert-es"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("<source src=\"" + pfad + "\" type=\"video/mp4\">");

        var videodatei = mockMvc.perform(get(pfad))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.parseMediaType("video/mp4")))
                .andReturn().getResponse();
        assertThat(videodatei.getContentAsByteArray()).isNotEmpty();

        var bereich = mockMvc.perform(get(pfad).header("Range", "bytes=0-99"))
                .andExpect(status().isPartialContent())
                .andExpect(content().contentTypeCompatibleWith(MediaType.parseMediaType("video/mp4")))
                .andReturn().getResponse();
        assertThat(bereich.getContentAsByteArray()).hasSize(100);
        assertThat(bereich.getHeader("Content-Range")).startsWith("bytes 0-99/");

        var untertitel = restTemplate.getForEntity(
                "http://localhost:" + port + "/video/sponsorplatz-demo-de.vtt", byte[].class);
        assertThat(untertitel.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(untertitel.getHeaders().getContentType()).isEqualTo(MediaType.parseMediaType("text/vtt"));
        assertThat(new String(untertitel.getBody(), java.nio.charset.StandardCharsets.UTF_8)).startsWith("WEBVTT");

        mockMvc.perform(get("/sponsoren"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("href=\"/so-funktioniert-es\"")));
    }

    @Test
    void deutscheUntertitelSindOhneAnmeldungAlsWebvttErreichbar() throws Exception {
        var response = restTemplate.getForEntity(
                "http://localhost:" + port + "/video/sponsorplatz-erklaert-de.vtt", byte[].class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        MediaType contentType = response.getHeaders().getContentType();
        assertThat(contentType).as("Content-Type der Untertitel").isEqualTo(MediaType.parseMediaType("text/vtt"));
        assertThat(response.getBody()).isNotEmpty();
        assertThat(new String(response.getBody(), java.nio.charset.StandardCharsets.UTF_8))
                .startsWith("WEBVTT")
                .contains("Für Vereine ist Sponsorplatz");
    }
}
