package ch.sponsorplatz.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.util.ClassUtils;

class ExternerFehlermeldedienstTest {

    @Test
    void keineSentryAbhaengigkeit() throws IOException {
        assertThat(Files.readString(Path.of("pom.xml"), StandardCharsets.UTF_8))
                .doesNotContain("io.sentry");
        assertThat(ClassUtils.isPresent("io.sentry.Sentry", getClass().getClassLoader())).isFalse();
    }

    @Test
    void propertiesUndTemplatesEnthaltenKeineSentryKonfigurationOderEinbindung() throws IOException {
        Path resources = Path.of("src/main/resources");
        try (Stream<Path> properties = Files.list(resources)) {
            pruefeInhalte(properties.filter(path -> path.getFileName().toString().startsWith("application")
                    && path.getFileName().toString().endsWith(".properties")));
        }
        try (Stream<Path> templates = Files.walk(resources.resolve("templates"))) {
            pruefeInhalte(templates.filter(path -> path.toString().endsWith(".html")));
        }
    }

    private static void pruefeInhalte(Stream<Path> pfade) throws IOException {
        for (Path path : pfade.toList()) {
            assertThat(Files.readString(path, StandardCharsets.UTF_8))
                    .as(path.toString())
                    .doesNotContainIgnoringCase("sentry");
        }
    }
}
