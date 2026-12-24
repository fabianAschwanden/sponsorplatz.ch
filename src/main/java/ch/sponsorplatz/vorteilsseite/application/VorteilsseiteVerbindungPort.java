package ch.sponsorplatz.vorteilsseite.application;

import java.util.List;
import java.util.UUID;

public interface VorteilsseiteVerbindungPort {

    List<VorteilsseiteVereinView> findeVerbundeneVereine(UUID partnerId);

    boolean istVerbunden(UUID partnerId, UUID vereinId);
}
