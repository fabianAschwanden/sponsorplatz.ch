package ch.sponsorplatz.vorteilsseite.application;

import java.util.UUID;

public interface VorteilsseiteProtokollPort {

    void protokolliere(
            UUID benutzerId, UUID seiteId, UUID vorteilId, VorteilsseiteProtokollAktion aktion);
}
