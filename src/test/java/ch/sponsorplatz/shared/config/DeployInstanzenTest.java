package ch.sponsorplatz.shared.config;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Prüft die produktive Instanz ({@code compose.live.yml}) gegen die Demo ({@code compose.yml}).
 *
 * <p>{@link DeployHaertungTest} prüft Härtung, Budget und Geheimnisse an der Demo. Hier gilt: Bis auf Namen,
 * Profil und Router sind beide Dateien gleich, also gelten dieselben Regeln auch für die Produktion.
 */
class DeployInstanzenTest {

    private static final Path ORDNER = Path.of("deploy", "infomaniak");

    private static Map<String, Object> demo;
    private static Map<String, Object> live;

    @BeforeAll
    static void lade() throws IOException {
        demo = new Yaml().load(Files.readString(ORDNER.resolve("compose.yml")));
        live = new Yaml().load(Files.readString(ORDNER.resolve("compose.live.yml")));
    }

    @Test
    @DisplayName("Die Produktion ist eine eigene App: Name, Images und Labels gehören nur ihr")
    void eigeneApp() {
        assertThat(live.get("name")).isEqualTo("sponsorplatz-live");
        assertThat(dienst(live, "app").get("image")).isEqualTo("sponsorplatz-live:current");
        assertThat(dienst(live, "db").get("image")).isEqualTo("sponsorplatz-live:db-current");
        assertThat(labels().keySet()).filteredOn(k -> k.startsWith("traefik.http."))
                .allMatch(k -> k.matches("traefik\\.http\\.(routers|services|middlewares)\\.sponsorplatz-live[.-].+"));
        assertThat(labels()).noneSatisfy((k, v) -> assertThat(String.valueOf(v)).contains("sponsorplatz.apps.urinet.ch"));
    }

    @Test
    @DisplayName("Die Produktion läuft fest mit dem Profil prod, ohne Schalter für Demodaten")
    void nieDemodaten() {
        assertThat(abbildung(dienst(live, "app").get("environment")).get("SPRING_PROFILES_ACTIVE")).isEqualTo("prod");
    }

    @Test
    @DisplayName("Härtung, Limits, Geheimnisse, Volumes und Netze sind dieselben wie in der Demo")
    void sonstGleich() {
        assertThat(ohneUnterschiede(live)).isEqualTo(ohneUnterschiede(demo));
    }

    @Test
    @DisplayName("Vorschau-Schutz, Drosselung und noindex der Demo gelten unter eigenem Namen auch in der Produktion")
    void gleicheLabels() {
        abbildung(dienst(demo, "app").get("labels")).forEach((schluessel, wert) -> {
            String name = fuerLive(schluessel);
            String erwartet = fuerLive(String.valueOf(wert));
            if (name.equals("traefik.http.routers.sponsorplatz-live.middlewares")) {
                erwartet = "sponsorplatz-live-noindex-pruefadresse," + erwartet;
            }
            assertThat(String.valueOf(labels().get(name))).as(name).isEqualTo(erwartet);
        });
        assertThat(labels().get("traefik.http.middlewares.sponsorplatz-live-noindex-pruefadresse.headers"
                + ".customresponseheaders.X-Robots-Tag")).isEqualTo("noindex, nofollow");
    }

    /** Name der App klein geschrieben; «Sponsorplatz Vorschau» und SPONSORPLATZ_… bleiben. */
    private static String fuerLive(String text) {
        return text.replace("sponsorplatz", "sponsorplatz-live");
    }

    @Test
    @DisplayName("Die Domain hat eigene Router: Anwendung, Prüfpfad, /sca und www schliessen sich aus")
    void domainRouterSchliessenSichAus() {
        Map<String, Object> labels = labels();
        String r = "traefik.http.routers.";
        String domain = "Host(`sponsorplatz.ch`)";

        assertThat(labels.get(r + "sponsorplatz-live-ch.rule"))
                .isEqualTo(domain + " && !Path(`/livez`) && !Path(`/sca`) && !PathPrefix(`/sca/`)");
        assertThat(labels.get(r + "sponsorplatz-live-ch-health.rule")).isEqualTo(domain + " && Path(`/livez`)");
        assertThat(labels.get(r + "sponsorplatz-live-ch-sca.rule"))
                .isEqualTo(domain + " && (Path(`/sca`) || PathPrefix(`/sca/`))");
        assertThat(labels.get(r + "sponsorplatz-live-www.rule")).isEqualTo("Host(`www.sponsorplatz.ch`)");
        assertThat(labels.get(r + "sponsorplatz-live.middlewares"))
                .as("Die Prüfadresse hat denselben Schutz wie die Domain und bleibt immer auf noindex")
                .isEqualTo("sponsorplatz-live-noindex-pruefadresse," + labels.get(r + "sponsorplatz-live-ch.middlewares"));
        assertThat(labels.get(r + "sponsorplatz-live-ch-health.middlewares")).isEqualTo("sponsorplatz-live-drossel-health");
        assertThat(labels.get(r + "sponsorplatz-live-ch-sca.middlewares"))
                .isEqualTo("sponsorplatz-live-sca," + labels.get(r + "sponsorplatz-live-ch.middlewares"));
        assertThat(labels.get(r + "sponsorplatz-live-www.middlewares"))
                .isEqualTo("sponsorplatz-live-www," + labels.get(r + "sponsorplatz-live-ch.middlewares"));
        for (String router : List.of("sponsorplatz-live-ch", "sponsorplatz-live-ch-health", "sponsorplatz-live-ch-sca", "sponsorplatz-live-www")) {
            assertThat(labels.get(r + router + ".tls.certresolver")).as(router).isEqualTo("le");
            assertThat(labels.get(r + router + ".entrypoints")).as(router).isEqualTo("websecure");
        }
    }

    @Test
    @DisplayName("/sca leitet auf den SCA-Stand weiter, www dauerhaft auf die Domain ohne www")
    void weiterleitungen() {
        Map<String, Object> labels = labels();
        String m = "traefik.http.middlewares.";
        Pattern sca = Pattern.compile(
                String.valueOf(labels.get(m + "sponsorplatz-live-sca.redirectregex.regex")).replace("$$", "$"));
        String scaZiel = String.valueOf(labels.get(m + "sponsorplatz-live-sca.redirectregex.replacement")).replace("$$", "$");
        Pattern www = Pattern.compile(
                String.valueOf(labels.get(m + "sponsorplatz-live-www.redirectregex.regex")).replace("$$", "$"));
        String wwwZiel = String.valueOf(labels.get(m + "sponsorplatz-live-www.redirectregex.replacement")).replace("$$", "$");

        assertThat(ersetze(sca, "https://sponsorplatz.ch/sca", scaZiel)).isEqualTo("https://sca.urinet.ch/");
        assertThat(ersetze(sca, "https://sponsorplatz.ch/sca/", scaZiel)).isEqualTo("https://sca.urinet.ch/");
        assertThat(ersetze(sca, "https://sponsorplatz.ch/sca/ok/liste?x=1", scaZiel))
                .isEqualTo("https://sca.urinet.ch/ok/liste?x=1");
        assertThat(ersetze(sca, "https://sponsorplatz.ch/sca?x=1", scaZiel)).isEqualTo("https://sca.urinet.ch/?x=1");
        for (String host : List.of("www.sponsorplatz.ch", "WWW.Sponsorplatz.ch", "www.sponsorplatz.ch:443", "www.sponsorplatz.ch.")) {
            assertThat(ersetze(www, "https://" + host + "/", wwwZiel)).as(host).isEqualTo("https://sponsorplatz.ch/");
            assertThat(ersetze(www, "https://" + host + "/login?x=1", wwwZiel)).as(host)
                    .isEqualTo("https://sponsorplatz.ch/login?x=1");
        }
        assertThat(ersetze(www, "https://www.sponsorplatz.ch/kunde/?fuer=vorstand", wwwZiel))
                .isEqualTo("https://sponsorplatz.ch/kunde/?fuer=vorstand");
        assertThat(labels.get(m + "sponsorplatz-live-www.redirectregex.permanent")).isEqualTo("true");
        assertThat(labels.keySet()).noneMatch(k -> k.startsWith(m + "sponsorplatz-live-sca.") && k.endsWith(".permanent"));
    }

    @Test
    @DisplayName("Jeder Router ausser dem Prüfpfad trägt die Schutz-Middlewares, auch hinter einer Weiterleitung")
    void schutzAufJedemRouter() {
        Map<String, Object> labels = labels();
        String schutz = "${SPONSORPLATZ_MIDDLEWARES:-sponsorplatz-live-drossel,"
                + "sponsorplatz-live-vorschau,sponsorplatz-live-noindex}";

        labels.keySet().stream().filter(k -> k.matches("traefik\\.http\\.routers\\..+\\.rule")).forEach(regel -> {
            String middlewares = String.valueOf(labels.get(regel.replaceFirst("\\.rule$", ".middlewares")));
            if (String.valueOf(labels.get(regel)).endsWith(") && Path(`/livez`)")) {
                assertThat(middlewares).as(regel).isEqualTo("sponsorplatz-live-drossel-health");
            } else {
                assertThat(middlewares).as(regel).endsWith(schutz);
            }
        });
    }

    /** Alles ausser Name, Images, Profil, Adresse und Labels. */
    private static Map<String, Object> ohneUnterschiede(Map<String, Object> compose) {
        Map<String, Object> kopie = new Yaml().load(new Yaml().dump(compose));
        kopie.remove("name");
        abbildung(kopie.get("services")).values().forEach(d -> abbildung(d).remove("image"));
        Map<String, Object> app = dienst(kopie, "app");
        app.remove("labels");
        abbildung(app.get("environment")).keySet().removeAll(List.of("SPRING_PROFILES_ACTIVE", "BASIS_URL"));
        return kopie;
    }

    /** Ersetzung wie Traefik: Go-Platzhalter ${1} entspricht Javas $1; ohne Treffer ginge die Anfrage durch. */
    private static String ersetze(Pattern muster, String url, String ziel) {
        assertThat(muster.matcher(url).find()).as("Weiterleitung greift für %s", url).isTrue();
        return muster.matcher(url).replaceFirst(ziel.replace("${", "$").replace("}", ""));
    }

    private static Map<String, Object> labels() {
        return abbildung(dienst(live, "app").get("labels"));
    }

    private static Map<String, Object> dienst(Map<String, Object> compose, String name) {
        return abbildung(abbildung(compose.get("services")).get(name));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> abbildung(Object wert) {
        return (Map<String, Object>) wert;
    }
}
