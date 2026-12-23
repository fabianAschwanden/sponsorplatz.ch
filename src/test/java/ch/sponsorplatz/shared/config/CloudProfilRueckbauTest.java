package ch.sponsorplatz.shared.config;

import java.io.IOException;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import static org.assertj.core.api.Assertions.assertThat;

class CloudProfilRueckbauTest {

    @Test
    void enthaeltKeineCloudProfilKonfigurationsdateien() throws IOException {
        var resources = new PathMatchingResourcePatternResolver()
                .getResources("classpath*:application-cloud-*.properties");

        assertThat(resources).isEmpty();
    }
}
