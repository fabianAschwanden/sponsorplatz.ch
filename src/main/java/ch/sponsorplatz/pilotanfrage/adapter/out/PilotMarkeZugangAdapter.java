package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.pilotanfrage.application.PilotMarkeZugangPort;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.sponsorart.application.SponsorArtAnwendung;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class PilotMarkeZugangAdapter implements PilotMarkeZugangPort {

    private final SponsorArtAnwendung sponsorArt;
    private final MitgliedschaftService mitgliedschaften;

    public PilotMarkeZugangAdapter(
            SponsorArtAnwendung sponsorArt, MitgliedschaftService mitgliedschaften) {
        this.sponsorArt = sponsorArt;
        this.mitgliedschaften = mitgliedschaften;
    }

    @Override
    public boolean hatZugang(PilotAnfrage anfrage) {
        return anfrage.rolle() == PilotAnfrageRolle.SPONSOR
                && anfrage.sponsorArt() == PilotSponsorArt.MARKE
                && sponsorArt.findeMarkeMitPilotZugang(anfrage.organisationsName()).isPresent();
    }

    @Override
    public Optional<PilotMarke> findeMarke(String name) {
        return sponsorArt.findeMarkeNachName(name)
                .map(marke -> new PilotMarke(
                        marke.id(), marke.name(), marke.pilotZugang(),
                        mitgliedschaften.existierenMitgliedschaftenFuerOrg(marke.id())));
    }
}
