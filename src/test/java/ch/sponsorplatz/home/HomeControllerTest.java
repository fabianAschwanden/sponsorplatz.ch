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
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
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
    void startseiteZeigtBeschriftetesVideoOhneAutoplayUndSzenenliste() throws Exception {
        ohneEngagements();

        String html = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        var videoTag = Pattern.compile("<video\\b([^>]*)>").matcher(html);
        assertThat(videoTag.find()).isTrue();
        assertThat(videoTag.group(1))
                .contains("controls", "playsinline", "preload=\"none\"",
                        "poster=\"/video/sponsorplatz-erklaert-poster.jpg\"",
                        "aria-labelledby=\"index-video-title\"")
                .doesNotContain("autoplay", "loop");
        assertThat(html).contains(
                "Sponsorplatz in 80 Sekunden",
                "<source src=\"/video/sponsorplatz-erklaert-16x9.mp4\" type=\"video/mp4\">",
                "<track kind=\"captions\" srclang=\"de\" label=\"Deutsch\"",
                "src=\"/video/sponsorplatz-erklaert-de.vtt\" default>",
                "Was im Video gesagt wird");
        String szenenliste = abschnitt(html, "<ol>", "</ol>");
        int vorherigeSzene = -1;
        for (String sprechtext : List.of(
                "Weniger Bittbriefe. Mehr Partner, die wirklich passen.",
                "Auf Sponsorplatz beschreibt ein Verein einmal, was er bietet. Zum Beispiel eine Standaktion am Turnier, den Newsletter an die Mitglieder oder die Hallenbande.",
                "Sponsoren aus der Region suchen nach Ort und Sportart. Und finden Pakete, die zu ihnen passen.",
                "Sie fragen gezielt an. Der Verein sagt zu, und ein Engagement entsteht.",
                "Und die Mitglieder? Sie haben auch etwas davon. Der Verein zeigt ihnen seine Vorteile auf einer eigenen Seite. Teilen geht mit Link und QR-Plakat.",
                "Der Sponsor sieht seine Engagements im Cockpit. Und beide Seiten sehen, wie oft die Vorteilsseite aufgerufen wird.",
                "Für Vereine ist Sponsorplatz in der Pilotphase kostenlos. Die Daten bleiben in der Schweiz. Wir starten in ausgewählten Regionen.",
                "Jetzt mitmachen, auf sponsorplatz.ch.")) {
            int naechsteSzene = szenenliste.indexOf(sprechtext);
            assertThat(naechsteSzene).isGreaterThan(vorherigeSzene);
            vorherigeSzene = naechsteSzene;
        }
    }

    @Test
    void hilfeseiteIstOeffentlichUebersetztUndMitMetadatenAusgeliefert() throws Exception {
        for (String[] spracheUndTitel : List.of(
                new String[]{"de", "So funktioniert es, Schritt für Schritt", "",
                        "So funktioniert es — Sponsorplatz"},
                new String[]{"fr", "Comment ça marche, étape par étape", "La vidéo est parlée en allemand.",
                        "Comment fonctionne Sponsorplatz"},
                new String[]{"it", "Come funziona, passo dopo passo", "Il video è parlato in tedesco.",
                        "Come funziona Sponsorplatz"},
                new String[]{"en", "How it works, step by step", "The video is spoken in German.",
                        "How Sponsorplatz works"})) {
            String html = mockMvc.perform(get("/so-funktioniert-es").param("lang", spracheUndTitel[0]))
                    .andExpect(status().isOk())
                    .andExpect(view().name("home/so-funktioniert-es"))
                    .andExpect(model().attribute("aktiveSeite", "so-funktioniert-es"))
                    .andReturn().getResponse().getContentAsString();

            assertThat(html).contains(spracheUndTitel[1],
                    "rel=\"canonical\" href=\"http://localhost:8080/so-funktioniert-es\"",
                    "property=\"og:url\" content=\"http://localhost:8080/so-funktioniert-es\"",
                    "property=\"og:image\" content=\"http://localhost:8080/video/sponsorplatz-demo-poster.jpg\"",
                    "property=\"og:title\" content=\"" + spracheUndTitel[3] + "\"",
                    "aria-labelledby=\"so-funktioniert-es-video-titel\"",
                    "controls playsinline preload=\"none\"",
                    "poster=\"/video/sponsorplatz-demo-poster.jpg\"",
                    "<source src=\"/video/sponsorplatz-demo-16x9.mp4\" type=\"video/mp4\">",
                    "<track kind=\"captions\" srclang=\"de\" label=\"Deutsch\"",
                    "src=\"/video/sponsorplatz-demo-de.vtt\" default>",
                    "href=\"/so-funktioniert-es\"");
            assertThat(Pattern.compile("<video\\b[^>]*>").matcher(html).results().count()).isEqualTo(1);
            assertThat(Pattern.compile("<details\\b").matcher(html).results().count()).isZero();
            if (!"de".equals(spracheUndTitel[0])) {
                assertThat(html).contains(spracheUndTitel[2]);
            } else {
                assertThat(html).contains("<h3>Angebot</h3>", "<h3>Suche</h3>", "<h3>Zusage</h3>",
                        "<h3>Vorteile</h3>", "<h3>Wirkung</h3>", "href=\"/#anmelden\"");
            }
        }
    }

    @Test
    void abschrifttexteSindInAllenSprachenEigenstaendigUebersetzt() throws IOException {
        Properties deutsch = ladeNachrichten("messages_de_CH.properties");
        List<String> abschriftSchluessel = List.of(
                "hilfeseite.transkript.einleitung",
                "hilfeseite.transkript.angebot",
                "hilfeseite.transkript.suche",
                "hilfeseite.transkript.zusage",
                "hilfeseite.transkript.vorteile",
                "hilfeseite.transkript.wirkung",
                "hilfeseite.transkript.schluss");

        for (String datei : List.of(
                "messages_fr_CH.properties", "messages_it_CH.properties", "messages_en.properties")) {
            Properties uebersetzung = ladeNachrichten(datei);
            for (String schluessel : abschriftSchluessel) {
                assertThat(uebersetzung.getProperty(schluessel))
                        .as("%s in %s", schluessel, datei)
                        .isNotBlank()
                        .isNotEqualTo(deutsch.getProperty(schluessel));
            }
        }
    }

    @Test
    void hilfeseiteErlaubtHeadAberKeineAehnlichenUnterpfade() throws Exception {
        mockMvc.perform(head("/so-funktioniert-es"))
                .andExpect(status().isOk());

        for (String pfad : List.of(
                "/so-funktioniert-es/", "/so-funktioniert-es/x",
                "/so-funktioniert-es.html", "/hilfe")) {
            mockMvc.perform(get(pfad))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrlPattern("**/login"));
        }
    }

    @Test
    void startseiteVerlinktDirektUnterDemVideoAufDieHilfeseite() throws Exception {
        ohneEngagements();

        String html = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        int videoEnde = html.indexOf("</video>");
        int hilfeseitenLink = html.indexOf("href=\"/so-funktioniert-es\"", videoEnde);

        assertThat(videoEnde).isGreaterThanOrEqualTo(0);
        assertThat(hilfeseitenLink).isGreaterThan(videoEnde);
        assertThat(html.substring(videoEnde, hilfeseitenLink)).doesNotContain("</figure>");
        assertThat(html).contains("So funktioniert es, Schritt für Schritt");
        assertThat(html.split("href=\"/so-funktioniert-es\"", -1)).hasSize(3);
    }

    @Test
    void deutscheAbschriftEntsprichtDenUntertiteln() throws Exception {
        String html = mockMvc.perform(get("/so-funktioniert-es"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String vtt = new ClassPathResource("static/video/sponsorplatz-demo-de.vtt")
                .getContentAsString(StandardCharsets.UTF_8);
        List<String> untertitel = Pattern.compile("\\R\\R+").splitAsStream(vtt.trim())
                .filter(block -> !block.startsWith("WEBVTT"))
                .map(block -> {
                    String[] zeilen = block.split("\\R");
                    return String.join(" ", java.util.Arrays.copyOfRange(zeilen, 2, zeilen.length))
                            .replaceFirst("^Schritt (?:eins|zwei|drei|vier|fünf):\\s*", "");
                })
                .toList();
        var abschnitt = Pattern.compile("(?s)<div class=\"video-transkript\">(.*?)</div>").matcher(html);
        assertThat(abschnitt.find()).isTrue();
        var aussagen = Pattern.compile("<p class=\"transkript-aussage\">(.*?)</p>").matcher(abschnitt.group(1));
        List<String> abschrift = new java.util.ArrayList<>();
        while (aussagen.find()) {
            abschrift.add(aussagen.group(1).replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim());
        }

        assertThat(abschrift).hasSize(7);
        assertThat(String.join(" ", abschrift)).isEqualTo(String.join(" ", untertitel));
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
    void startseiteZeigtSechsGeschlosseneErklaerungenMitDatenschutzlink() throws Exception {
        ohneEngagements();

        String html = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String erklaerungen = abschnitt(html, "<section class=\"section wrap explanations\"",
                "</section>");

        assertThat(html.indexOf("id=\"vereine\"")).isLessThan(html.indexOf("id=\"erklaerungen\""));
        assertThat(html.indexOf("id=\"erklaerungen\"")).isLessThan(html.indexOf("id=\"baukasten\""));
        assertThat(html).contains("<a id=\"datenschutzerklaerung\" href=\"/datenschutz\"",
                        "<a id=\"impressum\" href=\"/impressum\"");
        assertThat(erklaerungen).contains("Neu hier?", "Was ist Sponsorplatz?",
                        "Was ist ein Sponsoring-Paket?", "Wie läuft es ab?", "Was kostet es?",
                        "Wer prüft die Anmeldungen und warum?", "Was passiert mit unseren Daten?",
                        "href=\"/datenschutz\"")
                .doesNotContain(" open", " open=");
        assertThat(Pattern.compile("<details\\b").matcher(erklaerungen).results().count()).isEqualTo(6);
    }

    @Test
    void sponsorenSeiteZeigtDreiGeschlosseneErklaerungen() throws Exception {
        String html = mockMvc.perform(get("/sponsoren"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("Was finde ich hier?", "Wie frage ich an?",
                        "Was bedeutet «aktiv» und «passiv»?")
                .doesNotContain(" open", " open=");
        assertThat(Pattern.compile("<details class=\"explanation\">").matcher(html).results().count())
                .isEqualTo(3);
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
    void alteAdressenLeitenImDevProfilOhneAnmeldungDauerhaftWeiterUndBehaltenDieAbfrage() throws Exception {
        for (var weiterleitung : java.util.Map.of(
                "/index.html", "/",
                "/kunde/index.html", "/kunde/").entrySet()) {
            mockMvc.perform(get(weiterleitung.getKey()))
                    .andExpect(status().isMovedPermanently())
                    .andExpect(header().string("Location", weiterleitung.getValue()));
            mockMvc.perform(get(weiterleitung.getKey()).queryParam("quelle", "verein"))
                    .andExpect(status().isMovedPermanently())
                    .andExpect(header().string("Location", weiterleitung.getValue() + "?quelle=verein"));
            mockMvc.perform(head(weiterleitung.getKey()))
                    .andExpect(status().isMovedPermanently())
                    .andExpect(header().string("Location", weiterleitung.getValue()));
            mockMvc.perform(head(weiterleitung.getKey()).queryParam("quelle", "verein"))
                    .andExpect(status().isMovedPermanently())
                    .andExpect(header().string("Location", weiterleitung.getValue() + "?quelle=verein"));
        }
    }

    @Test
    void startseiteRendertUebersetzt() throws Exception {
        ohneEngagements();

        mockMvc.perform(get("/").param("lang", "fr"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("De bons partenariats")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Nouveau ici ?")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("La vidéo est parlée en allemand.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Sponsorplatz en 80 secondes")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Sur Sponsorplatz, une association présente une fois ce qu’elle propose.")));
        mockMvc.perform(get("/").param("lang", "it"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("È la prima volta qui?")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Il video è parlato in tedesco.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Sponsorplatz in 80 secondi")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Su Sponsorplatz, un’associazione presenta una volta ciò che offre.")));
        mockMvc.perform(get("/").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("New here?")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("The video is spoken in German.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Sponsorplatz in 80 seconds")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("On Sponsorplatz, a club describes what it offers once.")));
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

    private Properties ladeNachrichten(String datei) throws IOException {
        Properties properties = new Properties();
        try (var reader = new InputStreamReader(
                new ClassPathResource(datei).getInputStream(), StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        return properties;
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
