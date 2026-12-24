package ch.sponsorplatz.sponsorart.application;

import ch.sponsorplatz.sponsorart.domain.MarkenProgramm;
import ch.sponsorplatz.sponsorart.domain.SponsorArt;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public record SponsorArtAnsicht(
        String organisationsSlug,
        String organisationsName,
        SponsorArt art,
        UUID markeId,
        List<SponsorArtSpeicherPort.SponsorMarkeView> marken,
        List<SponsorRegionPort.RegionDaten> regionen,
        Set<UUID> marktgebiete,
        List<MarkenProgramm> verfuegbareProgramme,
        Set<UUID> teilnahmen) {

    public SponsorArtAnsicht {
        marken = List.copyOf(marken);
        regionen = List.copyOf(regionen);
        marktgebiete = Set.copyOf(marktgebiete);
        verfuegbareProgramme = List.copyOf(verfuegbareProgramme);
        teilnahmen = Set.copyOf(teilnahmen);
    }
}
