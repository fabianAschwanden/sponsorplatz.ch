package ch.sponsorplatz.e2e;

import io.cucumber.java.de.Dann;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;

import static org.assertj.core.api.Assertions.assertThat;

public class RueckbauProfilSteps {

    @Autowired
    private Environment environment;

    @Dann("sind keine Cloud-Profilgruppen konfiguriert")
    public void keineCloudProfilgruppenKonfiguriert() {
        assertThat(environment.getProperty("spring.profiles.group.cloud-azure")).isNull();
        assertThat(environment.getProperty("spring.profiles.group.cloud-free")).isNull();
    }
}
