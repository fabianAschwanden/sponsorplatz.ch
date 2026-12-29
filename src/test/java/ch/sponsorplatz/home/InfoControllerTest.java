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

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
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
    @WithAnonymousUser
    void rechtstextFusszeilenVerlinkenAufDieHilfeseite() throws Exception {
        for (String pfad : List.of("/impressum", "/datenschutz", "/agb")) {
            String html = mockMvc.perform(get(pfad))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            int fussBeginn = html.indexOf("<footer");
            int fussEnde = html.indexOf("</footer>", fussBeginn);

            assertThat(fussBeginn).as("Fusszeile auf %s", pfad).isGreaterThanOrEqualTo(0);
            assertThat(fussEnde).as("Ende der Fusszeile auf %s", pfad).isGreaterThan(fussBeginn);
            assertThat(html.substring(0, fussBeginn)).doesNotContain("href=\"/so-funktioniert-es\"");
            assertThat(html.substring(fussBeginn, fussEnde))
                    .contains("href=\"/so-funktioniert-es\"", "So funktioniert es");
        }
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
                .contains("Anlass-Seiten und Wettbewerb")
                .contains("Die Agentur oder Marke, die auf der Seite genannt ist, sieht die Angaben in ihrem geschützten")
                .contains("Für die Teilnahme an einem Wettbewerb auf einer Anlass-Seite brauchen wir keine Angaben zu deiner Person. Gespeichert werden nur eine zufällige Losnummer und der Zeitpunkt.")
                .contains("Wenn die Kontaktfunktion verfügbar ist, kannst du auf der Anlass-Seite freiwillig Vorname, Nachname und Telefonnummer und/oder E-Mail-Adresse hinterlassen, unabhängig vom Wettbewerb. Gespeichert werden auch, zu welchem Anlass und welcher Organisation die Anfrage gehört, ihr Status sowie der Wortlaut und Zeitpunkt deiner Einwilligung. Die Agentur oder Marke, die auf der Seite genannt ist, sieht die Angaben in ihrem geschützten Kontaktbereich. Den Link für den Widerruf zeigen wir dir direkt nach dem Absenden. Bewahre ihn auf, wir verschicken ihn hier nicht per E-Mail. Beim Widerruf werden die Kontaktangaben und die Einwilligung gelöscht.")
                .contains("Weiterleitung an die Agentur oder Marke gemäss deiner Einwilligung.")
                .contains("erhält die Kontaktangaben einer Anfrage nur mit deiner Einwilligung und sieht sie im geschützten Kontaktbereich.")
                .contains("Dasselbe gilt für Kontaktangaben, die du auf einer Anlass-Seite hinterlässt.")
                .contains("Für die Vorteilsseiten zählen wir selbst, wie oft eine Seite pro Tag aufgerufen wird, wie viele Aufrufe über einen QR-Code kommen und wie viele Beratungsanfragen eingehen. Gespeichert werden nur diese Tagessummen, keine IP-Adressen, Gerätekennungen oder anderen Angaben zu einzelnen Personen.")
                .contains("protokollieren im normalen Ablauf keine E-Mail-Adressen, Namen,")
                .doesNotContain("zuständige Agentur")
                .doesNotContain("keine automatische Löschfrist eingerichtet")
                .doesNotContain("erscheinen derzeit zusätzlich in den")
                .doesNotContain("Wenn du eine UID-Nummer angibst, kann sie für die Plausibilitätsprüfung im Handelsregister Zefix abgeglichen werden.")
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
    @DisplayName("Stand-Daten sind fest und bleiben in allen Sprachen im Schweizer Format")
    @WithAnonymousUser
    void rechtsseitenVerwendenFesteStandDatenInAllenSprachen() throws Exception {
        for (String sprache : List.of("de", "fr", "it", "en")) {
            for (Map.Entry<String, String> seite : Map.of(
                    "/datenschutz", "29.12.2026",
                    "/agb", "26.11.2026").entrySet()) {
                mockMvc.perform(get(seite.getKey()).param("lang", sprache))
                        .andExpect(status().isOk())
                        .andExpect(content().string(org.hamcrest.Matchers.containsString(
                                "Stand: <span>" + seite.getValue() + "</span>")));
            }
        }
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
