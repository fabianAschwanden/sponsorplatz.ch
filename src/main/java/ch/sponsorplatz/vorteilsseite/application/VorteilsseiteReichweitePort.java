package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.ReichweiteArt;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface VorteilsseiteReichweitePort {

    void zaehle(UUID vorteilsseiteId, LocalDate tag, ReichweiteArt art);

    List<VorteilsseiteReichweiteEintrag> findeFuerSeiteZwischen(
            UUID vorteilsseiteId, LocalDate von, LocalDate bis);
}
