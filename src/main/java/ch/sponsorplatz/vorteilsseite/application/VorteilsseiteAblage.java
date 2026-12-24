package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.Vorteilsseite;

import java.util.Optional;

public interface VorteilsseiteAblage {

    void speichere(Vorteilsseite seite);

    Optional<VorteilsseiteDaten> findeNachKurzlink(String kurzlink);
}
