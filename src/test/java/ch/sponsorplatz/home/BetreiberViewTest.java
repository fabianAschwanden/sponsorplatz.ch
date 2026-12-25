package ch.sponsorplatz.home;

import ch.sponsorplatz.shared.config.OeffentlichProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BetreiberViewTest {

    @Test
    @DisplayName("View übernimmt gesetzte Angaben und erkennt einen leeren Betreiber")
    void viewUebernimmtAngaben() {
        OeffentlichProperties.Betreiber betreiber = new OeffentlichProperties.Betreiber();
        BetreiberView leer = BetreiberView.aus(betreiber);
        betreiber.setName("Beispielbetreiber");
        betreiber.setAnschrift("Beispielweg 1\n8000 Beispielstadt");
        betreiber.setUid("CHE-000.000.000");
        betreiber.setKontakt("kontakt@example.test");

        BetreiberView gesetzt = BetreiberView.aus(betreiber);

        assertThat(leer.istVorhanden()).isFalse();
        assertThat(gesetzt).isEqualTo(new BetreiberView("Beispielbetreiber",
                "Beispielweg 1\n8000 Beispielstadt", "CHE-000.000.000", "kontakt@example.test"));
        assertThat(gesetzt.istVorhanden()).isTrue();
    }
}
