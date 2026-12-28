package ch.sponsorplatz.benutzer;

import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@ActiveProfiles("prod")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:oidc-anmeldekette-prod;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false",
        "spring.flyway.locations=classpath:db/migration",
        "management.server.port=0",
        "sponsorplatz.drosselung.schluessel=lokaler-test-schluessel-0123456789-0123456789"
})
class OidcAnmeldeketteProdIT extends OidcAnmeldeketteTestSupport {
}
