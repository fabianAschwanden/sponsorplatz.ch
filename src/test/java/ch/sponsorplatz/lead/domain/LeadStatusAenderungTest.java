package ch.sponsorplatz.lead.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class LeadStatusAenderungTest {

    @Test
    void erlaubtBeratungKundeDirektUndZuruecksetzenMitNeuemZeitpunkt() {
        Instant erstelltAm = Instant.parse("2026-12-24T10:00:00Z");
        Instant ersterWechsel = Instant.parse("2026-12-25T10:00:00Z");
        Instant zweiterWechsel = Instant.parse("2026-12-26T10:00:00Z");
        var neu = new LeadStatusAenderung(LeadStatus.NEU, erstelltAm);

        var beratung = neu.setze(LeadStatus.BERATUNG, ersterWechsel);
        var kunde = beratung.setze(LeadStatus.KUNDE, zweiterWechsel);
        var direktKunde = neu.setze(LeadStatus.KUNDE, ersterWechsel);
        var zurueckgesetzt = direktKunde.setze(LeadStatus.NEU, zweiterWechsel);

        assertThat(beratung).isEqualTo(new LeadStatusAenderung(LeadStatus.BERATUNG, ersterWechsel));
        assertThat(kunde).isEqualTo(new LeadStatusAenderung(LeadStatus.KUNDE, zweiterWechsel));
        assertThat(direktKunde.status()).isEqualTo(LeadStatus.KUNDE);
        assertThat(zurueckgesetzt).isEqualTo(new LeadStatusAenderung(LeadStatus.NEU, zweiterWechsel));
        assertThat(zurueckgesetzt.setze(LeadStatus.NEU, Instant.MAX)).isSameAs(zurueckgesetzt);
    }
}
