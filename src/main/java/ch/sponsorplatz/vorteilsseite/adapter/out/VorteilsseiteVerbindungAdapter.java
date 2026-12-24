package ch.sponsorplatz.vorteilsseite.adapter.out;

import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteVereinView;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteVerbindungPort;
import ch.sponsorplatz.anfrage.application.SponsoringVerbindungPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class VorteilsseiteVerbindungAdapter implements VorteilsseiteVerbindungPort {

    private final SponsoringVerbindungPort verbindungen;

    public VorteilsseiteVerbindungAdapter(SponsoringVerbindungPort verbindungen) {
        this.verbindungen = verbindungen;
    }

    @Override
    public List<VorteilsseiteVereinView> findeVerbundeneVereine(UUID partnerId) {
        return verbindungen.findeVerbundeneVereine(partnerId).stream()
                .map(verein -> new VorteilsseiteVereinView(
                        verein.id(), verein.name(), verein.slug()))
                .toList();
    }

    @Override
    public boolean istVerbunden(UUID partnerId, UUID vereinId) {
        return verbindungen.istVerbunden(vereinId, partnerId);
    }
}
