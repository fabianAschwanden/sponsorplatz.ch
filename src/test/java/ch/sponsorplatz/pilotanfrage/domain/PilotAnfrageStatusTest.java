package ch.sponsorplatz.pilotanfrage.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PilotAnfrageStatusTest {

    @Test
    void vorgemerkteAnfrageKannSpaeterZugesagtWerden() {
        assertThat(PilotAnfrageStatus.VORGEMERKT.vormerken()).isEqualTo(PilotAnfrageStatus.VORGEMERKT);
        assertThat(PilotAnfrageStatus.VORGEMERKT.zusagen()).isEqualTo(PilotAnfrageStatus.ZUGESAGT);
    }

    @Test
    void absageOhneGrundIstUnmoeglich() {
        assertThatThrownBy(() -> PilotAnfrageStatus.NEU.ablehnen("  "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void bereitsEntschiedeneAnfrageKannNichtNochmalsZugesagtWerden() {
        assertThatThrownBy(() -> PilotAnfrageStatus.ZUGESAGT.zusagen())
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> PilotAnfrageStatus.ABGELEHNT.zusagen())
                .isInstanceOf(IllegalStateException.class);
    }
}
