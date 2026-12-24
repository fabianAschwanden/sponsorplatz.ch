package ch.sponsorplatz.e2e;

import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class VorteilsseiteReichweiteSteps {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mockMvc;

    private String kurzlink;
    private Map<String, Long> zaehlungen;
    private Map<Locale, String> teilenTexte;
    private final Map<Locale, String> keineBelohnung = Map.of(
            Locale.forLanguageTag("de-CH"), "keine Belohnung",
            Locale.forLanguageTag("en"), "no reward",
            Locale.forLanguageTag("fr-CH"), "aucune récompense",
            Locale.forLanguageTag("it-CH"), "alcuna ricompensa");

    @Wenn("ich die Teilen-Texte in allen vier Sprachen prüfe")
    public void teilenTexteInAllenSprachenPruefen() {
        teilenTexte = new HashMap<>();
        keineBelohnung.keySet().forEach(sprache -> teilenTexte.put(
                sprache,
                ResourceBundle.getBundle("messages", sprache).getString("vorteilsseite.text.107")));
    }

    @Dann("verspricht kein Teilen-Text eine Belohnung")
    public void teilenTexteVersprechenKeineBelohnung() {
        assertThat(teilenTexte).hasSize(4);
        keineBelohnung.forEach((sprache, hinweis) -> assertThat(teilenTexte.get(sprache))
                .containsIgnoringCase(hinweis)
                .doesNotContain("referral", "recommandation", "segnalazione", "angerechnet"));
    }

    @Wenn("ich die Vorteilsseite {string} normal und über den QR-Code aufrufe")
    public void seiteNormalUndPerQrAufrufen(String link) throws Exception {
        kurzlink = link;
        mockMvc.perform(get("/v/{kurzlink}", kurzlink))
                .andExpect(status().isOk());
        mockMvc.perform(get("/v/{kurzlink}", kurzlink).queryParam("q", "1"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/v/{kurzlink}", kurzlink).header("User-Agent", "Googlebot/2.1"))
                .andExpect(status().isOk());
    }

    @Dann("werden Aufrufe nach Herkunft gezählt und Bot-Aufrufe ausgelassen")
    public void aufrufeNachHerkunftZaehlen() {
        zaehlungen = new HashMap<>();
        jdbc.query("""
                select reichweite_tag.art, reichweite_tag.anzahl
                from reichweite_tag
                join vorteilsseite on vorteilsseite.id = reichweite_tag.vorteilsseite_id
                where vorteilsseite.kurzlink = ?
                """, result -> {
            zaehlungen.put(result.getString("art"), result.getLong("anzahl"));
        }, kurzlink);

        assertThat(zaehlungen).containsExactlyInAnyOrderEntriesOf(Map.of(
                "AUFRUF", 1L, "AUFRUF_QR", 1L));
    }
}
