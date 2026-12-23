package ch.sponsorplatz.architektur;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RuckbauInfrastrukturTest {

    @Test
    @DisplayName("Spec 01, 10.1: keine separaten Infrastrukturdefinitionen")
    void enthaeltKeineSeparatenInfrastrukturdefinitionen() {
        assertThat(Files.exists(Path.of("infra"))).isFalse();
    }
}
