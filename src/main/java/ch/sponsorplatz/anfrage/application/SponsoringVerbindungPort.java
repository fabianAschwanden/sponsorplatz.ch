package ch.sponsorplatz.anfrage.application;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface SponsoringVerbindungPort {

    boolean istVerbunden(UUID vereinId, UUID sponsorId);

    Set<UUID> findeVerbundeneSponsoren(UUID vereinId);

    List<VerbundenerVereinView> findeVerbundeneVereine(UUID sponsorId);
}
