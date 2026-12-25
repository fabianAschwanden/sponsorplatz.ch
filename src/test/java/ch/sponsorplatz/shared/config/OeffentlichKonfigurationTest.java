package ch.sponsorplatz.shared.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class OeffentlichKonfigurationTest {

    private final ApplicationContextRunner kontext = new ApplicationContextRunner()
            .withUserConfiguration(OeffentlichConfig.class);

    @Test
    @DisplayName("Öffentlich ohne Betreiberangaben lässt den Spring-Kontext nicht starten")
    void oeffentlichOhneAngabenBrichtKontextstartAb() {
        kontext.withPropertyValues("sponsorplatz.oeffentlich=true")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("Öffentlichschaltung gesperrt: "
                                    + "SPONSORPLATZ_BETREIBER_NAME und "
                                    + "SPONSORPLATZ_BETREIBER_ANSCHRIFT müssen gesetzt sein.");
                });
    }

    @Test
    @DisplayName("Öffentlich mit Betreiberangaben startet der Spring-Kontext")
    void oeffentlichMitAngabenStartetKontext() {
        kontext.withPropertyValues(
                        "sponsorplatz.oeffentlich=true",
                        "sponsorplatz.betreiber.name=Beispielbetreiber",
                        "sponsorplatz.betreiber.anschrift=Beispielweg 1")
                .run(context -> assertThat(context).hasNotFailed());
    }
}
