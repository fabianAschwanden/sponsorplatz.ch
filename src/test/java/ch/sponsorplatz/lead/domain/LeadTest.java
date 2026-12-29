package ch.sponsorplatz.lead.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class LeadTest {

    @Test
    void kontaktOhneEinwilligungKannNichtEntstehen() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Lead(
                UUID.randomUUID(), UUID.randomUUID(), LeadQuelle.VORTEILSSEITE, "VEREIN", UUID.randomUUID(),
                "Beispiel", "Kontakt", null, "kontakt@example.test", Instant.EPOCH, "a".repeat(64), null));
    }

    @Test
    void mindestensEinKontaktwegIstPflicht() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Lead(
                UUID.randomUUID(), UUID.randomUUID(), LeadQuelle.ANLASS, "VEREIN", UUID.randomUUID(),
                "Beispiel", "Kontakt", null, null, Instant.EPOCH, "a".repeat(64),
                LeadEinwilligung.beratungsanfrage(Instant.EPOCH, "Testwortlaut")));
    }

    @Test
    void quelleIstPflicht() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Lead(
                UUID.randomUUID(), UUID.randomUUID(), null, "VEREIN", UUID.randomUUID(),
                "Beispiel", "Kontakt", null, "kontakt@example.test", Instant.EPOCH, "a".repeat(64),
                LeadEinwilligung.beratungsanfrage(Instant.EPOCH, "Testwortlaut")));
    }
}
