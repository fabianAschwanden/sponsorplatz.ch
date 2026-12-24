package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.VorteilArt;
import ch.sponsorplatz.vorteilsseite.domain.VorteilZielgruppe;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VorteilsseiteViewTest {

    @Test
    void haeltDieVorteileAlsUnveraenderbareAnsicht() {
        List<VorteilView> bausteine = new ArrayList<>(List.of(
                new VorteilView("vorteil-eins", VorteilArt.AKTION, "Beispiel", "Text",
                        VorteilZielgruppe.ALLE,
                        "Bei der Partnerin", "Anderswo", null)));

        VorteilsseiteView view = new VorteilsseiteView(
                "Beispielverein", "Versicherungspartnerin", "abc23456", 1, bausteine, false);
        bausteine.clear();

        assertThat(view.vorteile()).hasSize(1);
        assertThatThrownBy(() -> view.vorteile().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
