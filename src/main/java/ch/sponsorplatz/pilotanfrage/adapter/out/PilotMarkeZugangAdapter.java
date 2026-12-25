package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.einladung.EinladungRepository;
import ch.sponsorplatz.pilotanfrage.application.PilotMarkeZugangPort;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.sponsorart.application.SponsorArtAnwendung;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

@Component
public class PilotMarkeZugangAdapter implements PilotMarkeZugangPort {

    private final SponsorArtAnwendung sponsorArt;
    private final MitgliedschaftService mitgliedschaften;
    private final EinladungRepository einladungen;
    private final OrganisationRepository organisationen;
    private final Clock clock;

    public PilotMarkeZugangAdapter(
            SponsorArtAnwendung sponsorArt,
            MitgliedschaftService mitgliedschaften,
            EinladungRepository einladungen,
            OrganisationRepository organisationen,
            Clock clock) {
        this.sponsorArt = sponsorArt;
        this.mitgliedschaften = mitgliedschaften;
        this.einladungen = einladungen;
        this.organisationen = organisationen;
        this.clock = clock;
    }

    @Override
    public boolean hatZugang(PilotAnfrage anfrage) {
        return anfrage.rolle() == PilotAnfrageRolle.SPONSOR
                && anfrage.sponsorArt() == PilotSponsorArt.MARKE
                && sponsorArt.findeMarkeMitPilotZugang(anfrage.organisationsName()).isPresent();
    }

    @Override
    public Optional<PilotMarke> findeMarke(String name) {
        return findeMarke(name, false);
    }

    @Override
    public Optional<PilotMarke> findeMarkeFuerUpdate(String name) {
        return findeMarke(name, true);
    }

    private Optional<PilotMarke> findeMarke(String name, boolean sperren) {
        return sponsorArt.findeMarkeNachName(name)
                .map(marke -> {
                    UUID markeId = marke.id();
                    if (sperren) {
                        organisationen.findeNachIdFuerUpdate(markeId)
                                .orElseThrow(() -> new IllegalStateException(
                                        "Die bestehende Marke ist nicht mehr verfügbar."));
                    }
                    return new PilotMarke(
                            markeId,
                            marke.name(),
                            marke.pilotZugang(),
                            mitgliedschaften.existierenMitgliedschaftenFuerOrg(markeId),
                            einladungen.hatOffeneEinladung(
                                    markeId, LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)));
                });
    }
}
