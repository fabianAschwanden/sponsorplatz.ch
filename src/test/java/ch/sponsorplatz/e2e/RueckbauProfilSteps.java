package ch.sponsorplatz.e2e;

import java.io.IOException;

import io.cucumber.java.de.Dann;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

public class RueckbauProfilSteps {

    @Autowired
    private ApplicationContext applicationContext;

    @Dann("existiert keine Cloud-Profil-Konfigurationsdatei")
    public void keineCloudProfilKonfigurationsdateiVorhanden() throws IOException {
        assertThat(applicationContext.getResources("classpath*:application-cloud-*.properties"))
                .isEmpty();
    }
}
