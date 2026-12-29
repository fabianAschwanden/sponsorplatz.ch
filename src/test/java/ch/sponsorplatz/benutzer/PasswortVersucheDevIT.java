package ch.sponsorplatz.benutzer;

import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@ActiveProfiles("dev")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:passwort-versuche-dev;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.jpa.show-sql=false"
})
class PasswortVersucheDevIT extends PasswortVersucheTestSupport {
}
