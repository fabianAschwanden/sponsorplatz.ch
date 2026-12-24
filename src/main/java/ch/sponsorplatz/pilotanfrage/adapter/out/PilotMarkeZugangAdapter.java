package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.pilotanfrage.application.PilotMarkeZugangPort;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt;
import ch.sponsorplatz.sponsorart.application.SponsorArtAnwendung;
import org.springframework.stereotype.Component;

@Component
public class PilotMarkeZugangAdapter implements PilotMarkeZugangPort {

    private final SponsorArtAnwendung sponsorArt;

    public PilotMarkeZugangAdapter(SponsorArtAnwendung sponsorArt) {
        this.sponsorArt = sponsorArt;
    }

    @Override
    public boolean hatZugang(PilotAnfrage anfrage) {
        return anfrage.rolle() == PilotAnfrageRolle.SPONSOR
                && anfrage.sponsorArt() == PilotSponsorArt.MARKE
                && sponsorArt.findeMarkeMitPilotZugang(anfrage.organisationsName()).isPresent();
    }
}
