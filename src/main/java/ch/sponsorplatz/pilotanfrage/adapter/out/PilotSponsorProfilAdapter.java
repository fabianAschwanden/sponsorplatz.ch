package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.pilotanfrage.application.PilotSponsorProfilPort;
import ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt;
import ch.sponsorplatz.sponsorart.application.SponsorArtAnwendung;
import ch.sponsorplatz.sponsorart.domain.SponsorArt;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.Optional;

@Component
public class PilotSponsorProfilAdapter implements PilotSponsorProfilPort {

    private final SponsorArtAnwendung sponsorArt;

    public PilotSponsorProfilAdapter(SponsorArtAnwendung sponsorArt) {
        this.sponsorArt = sponsorArt;
    }

    @Override
    public void erfasseArt(UUID organisationId, PilotSponsorArt sponsorArt) {
        if (sponsorArt == null) {
            return;
        }
        this.sponsorArt.erfasseSponsorArtAusPilot(organisationId, SponsorArt.valueOf(sponsorArt.name()));
    }

    @Override
    public Optional<UUID> findeMarkeMitPilotZugang(String name) {
        return sponsorArt.findeMarkeMitPilotZugang(name);
    }
}
