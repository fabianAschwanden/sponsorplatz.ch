package ch.sponsorplatz.shared.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(OeffentlichProperties.class)
public class OeffentlichConfig {
}
