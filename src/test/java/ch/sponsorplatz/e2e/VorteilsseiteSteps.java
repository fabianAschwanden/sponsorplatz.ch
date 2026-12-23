package ch.sponsorplatz.e2e;

import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Und;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class VorteilsseiteSteps {

    private static final Pattern FORMULAR = Pattern.compile("<form\\b[^>]*\\bid=\"anfrage\"[^>]*>");

    @Autowired
    private MockMvc mockMvc;

    private MvcResult antwort;
    private String vergleichsHtml;

    @Angenommen("ich vergleiche die Beispiel-Vorteilsseiten {string} und {string}")
    public void vorteilsseitenVergleichen(String ersterPfad, String zweiterPfad) throws Exception {
        MvcResult ersteAntwort = mockMvc.perform(get(ersterPfad)).andExpect(status().isOk()).andReturn();
        MvcResult zweiteAntwort = mockMvc.perform(get(zweiterPfad)).andExpect(status().isOk()).andReturn();
        assertThat(ersteAntwort.getResponse().getHeader("X-Robots-Tag")).isEqualTo("noindex, nofollow");
        assertThat(zweiteAntwort.getResponse().getHeader("X-Robots-Tag")).isEqualTo("noindex, nofollow");
        vergleichsHtml = ersteAntwort.getResponse().getContentAsString();
        assertThat(zweiteAntwort.getResponse().getContentAsString()).isEqualTo(vergleichsHtml);
    }

    @Dann("liefern beide Pfade denselben vollständigen Inhalt")
    public void beidePfadeLiefernDieselbeVorlage() {
        assertThat(vergleichsHtml).contains("Beispiel", "name=\"robots\" content=\"noindex, nofollow\"");
    }

    @Angenommen("ich öffne die Beispiel-Vorteilsseite {string}")
    public void vorteilsseiteOeffnen(String pfad) throws Exception {
        antwort = mockMvc.perform(get(pfad)).andExpect(status().isOk()).andReturn();
    }

    @Dann("ist die Beispielseite ohne Anmeldung erreichbar")
    public void seiteIstOeffentlich() {
        assertThat(antwort.getResponse().getStatus()).isEqualTo(200);
        assertThat(antwort.getResponse().getHeader("X-Robots-Tag")).isEqualTo("noindex, nofollow");
    }

    @Und("das Formular übermittelt keine Angaben")
    public void formularUebermitteltKeineAngaben() throws Exception {
        formularHatKeineSpeicherAdresse();
        assertThat(html()).contains("Das Formular übermittelt nichts");
    }

    @Dann("sagt das Formular, dass es nichts übermittelt")
    public void formularHinweisIstSichtbar() throws Exception {
        assertThat(html()).contains("Das Formular übermittelt nichts");
        formularHatKeineSpeicherAdresse();
    }

    @Dann("ist die Beispielseite als Beispiel und noindex gekennzeichnet")
    public void beispielIstNoindex() throws Exception {
        assertThat(html()).contains("Beispiel", "name=\"robots\" content=\"noindex, nofollow\"");
        assertThat(antwort.getResponse().getHeader("X-Robots-Tag")).isEqualTo("noindex, nofollow");
    }

    private void formularHatKeineSpeicherAdresse() throws Exception {
        Matcher formular = FORMULAR.matcher(html());
        assertThat(formular.find()).isTrue();
        assertThat(formular.group()).doesNotContain("action=");
    }

    private String html() throws Exception {
        return antwort.getResponse().getContentAsString();
    }
}
