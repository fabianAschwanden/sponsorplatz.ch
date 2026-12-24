package ch.sponsorplatz.engagement.domain;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class ErinnerungsFensterTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 12, 24);

    @Test
    void umfasstDieNeunzigTageVorAblauf() {
        assertThat(ErinnerungsFenster.istFaellig(HEUTE.plusDays(91), HEUTE, 90, false)).isFalse();
        assertThat(ErinnerungsFenster.istFaellig(HEUTE.plusDays(90), HEUTE, 90, false)).isTrue();
        assertThat(ErinnerungsFenster.istFaellig(HEUTE.plusDays(89), HEUTE, 90, false)).isTrue();
    }

    @Test
    void ueberspringtFehlendesEnddatumBereitsErinnertesUndAbgelaufenesEngagement() {
        assertThat(ErinnerungsFenster.istFaellig(null, HEUTE, 90, false)).isFalse();
        assertThat(ErinnerungsFenster.istFaellig(HEUTE.plusDays(30), HEUTE, 90, true)).isFalse();
        assertThat(ErinnerungsFenster.istFaellig(HEUTE.minusDays(1), HEUTE, 90, false)).isFalse();
    }
}
