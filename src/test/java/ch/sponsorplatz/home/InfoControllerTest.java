package ch.sponsorplatz.home;

import ch.sponsorplatz.shared.config.SecurityConfig;
import ch.sponsorplatz.shared.config.OeffentlichConfig;
import ch.sponsorplatz.shared.config.OeffentlichProperties;
import ch.sponsorplatz.benutzer.AppUserService;
import ch.sponsorplatz.benutzer.SponsorplatzUserDetailsService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Tests für statische Public-Pages (Impressum, Datenschutz, AGB).
 *
 * Test-IDs: INFO-01, INFO-02, PUB-03, PUB-04 in {@code docs/bestand/specs/TESTSTRATEGIE.md}.
 */
@WebMvcTest(InfoController.class)
@Import({SecurityConfig.class, OeffentlichConfig.class, InfoControllerTest.MockBeans.class})
@ActiveProfiles("dev")
class InfoControllerTest {

    @TestConfiguration
    static class MockBeans {
        @Bean
        AppUserService appUserService() { return mock(AppUserService.class); }
        @Bean
        SponsorplatzUserDetailsService userDetailsService() { return mock(SponsorplatzUserDetailsService.class); }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OeffentlichProperties oeffentlichProperties;

    @AfterEach
    void betreiberZuruecksetzen() {
        oeffentlichProperties.setOeffentlich(false);
        oeffentlichProperties.getBetreiber().setName("");
        oeffentlichProperties.getBetreiber().setAnschrift("");
        oeffentlichProperties.getBetreiber().setUid("");
        oeffentlichProperties.getBetreiber().setKontakt("");
    }

    @Test
    @DisplayName("INFO-01: GET /impressum → 200 + impressum-Template, public erreichbar")
    @WithAnonymousUser
    void impressumOeffentlichErreichbar() throws Exception {
        mockMvc.perform(get("/impressum"))
                .andExpect(status().isOk())
                .andExpect(view().name("home/impressum"));
    }

    @Test
    @DisplayName("Eingestellte Betreiberangaben erscheinen auf Impressum und Datenschutz")
    @WithAnonymousUser
    void rechtsseitenZeigenBetreiberangaben() throws Exception {
        oeffentlichProperties.getBetreiber().setName("Beispielbetreiber");
        oeffentlichProperties.getBetreiber().setAnschrift("Beispielweg 1\n8000 Beispielstadt");
        oeffentlichProperties.getBetreiber().setUid("CHE-000.000.000");
        oeffentlichProperties.getBetreiber().setKontakt("kontakt@example.test");

        mockMvc.perform(get("/impressum"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Beispielbetreiber")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("8000 Beispielstadt")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("CHE-000.000.000")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("mailto:kontakt@example.test")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("private Initiative"))));

        mockMvc.perform(get("/datenschutz"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Beispielbetreiber")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("CHE-000.000.000")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("mailto:kontakt@example.test")));
    }

    @Test
    @DisplayName("Ohne optionale UID und E-Mail zeigt die Rechtsseite das Kontaktformular")
    @WithAnonymousUser
    void optionaleAngabenBleibenOptional() throws Exception {
        oeffentlichProperties.getBetreiber().setName("Beispielbetreiber");
        oeffentlichProperties.getBetreiber().setAnschrift("Beispielweg 1");

        mockMvc.perform(get("/impressum"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Beispielbetreiber")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("href=\"/kontakt\"")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("UID-Nummer"))));
    }

    @Test
    @DisplayName("INFO-02: GET /datenschutz → 200 + datenschutz-Template, public erreichbar")
    @WithAnonymousUser
    void datenschutzOeffentlichErreichbar() throws Exception {
        String inhalt = mockMvc.perform(get("/datenschutz"))
                .andExpect(status().isOk())
                .andExpect(view().name("home/datenschutz"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        org.assertj.core.api.Assertions.assertThat(inhalt)
                .contains("Infomaniak", "Swiss Backup", "Hostpoint")
                .contains("12 Monate nach der letzten Änderung")
                .contains("12 Monate nach ihrem Zeitpunkt")
                .contains("protokollieren im normalen Ablauf keine E-Mail-Adressen, Namen,")
                .doesNotContain("keine automatische Löschfrist eingerichtet")
                .doesNotContain("erscheinen derzeit zusätzlich in den")
                .doesNotContain("Oracle", "Azure", "Google");
    }

    @Test
    @DisplayName("PUB-03: GET /agb → 200 + agb-Template, public erreichbar")
    @WithAnonymousUser
    void agbOeffentlichErreichbar() throws Exception {
        mockMvc.perform(get("/agb"))
                .andExpect(status().isOk())
                .andExpect(view().name("home/agb"));
    }

    @Test
    @DisplayName("PUB-04: Datenschutz-Seite dokumentiert den Verzicht auf Tracking")
    @WithAnonymousUser
    void datenschutzEnthaeltCookieBannerHinweis() throws Exception {
        mockMvc.perform(get("/datenschutz"))
                .andExpect(status().isOk())
                .andExpect(content().string(
                        org.hamcrest.Matchers.containsString("keine Analyse- oder")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Angaben zur verantwortlichen Stelle sind derzeit nicht vollständig hinterlegt")));
    }

    @Test
    @DisplayName("Ohne optionale Betreiberangaben bleibt der Impressumstext der Pilotphase erhalten")
    @WithAnonymousUser
    void impressumOhneAngabenZeigtBisherigenPilottext() throws Exception {
        String inhalt = mockMvc.perform(get("/impressum"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Kontakt-Formular")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("private Initiative")))
                .andReturn()
                .getResponse()
                .getContentAsString();

        org.assertj.core.api.Assertions.assertThat(inhalt)
                .doesNotContain("mailto:");
    }
}
