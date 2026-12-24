package ch.sponsorplatz.vorteilsseite.application;

import org.junit.jupiter.api.Test;

import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

import static org.assertj.core.api.Assertions.assertThat;

class VorteilsseiteTeilenTextTest {

    @Test
    void teiltInAllenSprachenMitDassEsKeineBelohnungGibt() {
        Map<Locale, String> keineBelohnung = Map.of(
                Locale.forLanguageTag("de-CH"), "keine Belohnung",
                Locale.forLanguageTag("en"), "no reward",
                Locale.forLanguageTag("fr-CH"), "aucune récompense",
                Locale.forLanguageTag("it-CH"), "alcuna ricompensa");

        keineBelohnung.forEach((sprache, hinweis) ->
                assertThat(ResourceBundle.getBundle("messages", sprache)
                        .getString("vorteilsseite.text.107"))
                        .containsIgnoringCase(hinweis)
                        .doesNotContain("referral", "recommandation", "segnalazione", "angerechnet"));
    }
}
