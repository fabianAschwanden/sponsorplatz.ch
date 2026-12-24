package ch.sponsorplatz.engagement.domain;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public final class ErinnerungsFenster {

    private ErinnerungsFenster() {
    }

    public static boolean istFaellig(LocalDate laufzeitBis, LocalDate heute,
                                     int vorlaufTage, boolean bereitsErinnert) {
        if (laufzeitBis == null || heute == null || bereitsErinnert || vorlaufTage < 0
                || laufzeitBis.isBefore(heute)) {
            return false;
        }
        return ChronoUnit.DAYS.between(heute, laufzeitBis) <= vorlaufTage;
    }
}
