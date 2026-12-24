package ch.sponsorplatz.benutzer.application;

import java.util.UUID;

/** Port für Daten anderer Bereiche, die bei einer Kontolöschung pseudonymisiert werden. */
public interface KontoLoeschungBeitrag {

    default void pruefe(UUID userId) {
    }

    void pseudonymisiere(UUID userId, String email, String anzeigename);
}
