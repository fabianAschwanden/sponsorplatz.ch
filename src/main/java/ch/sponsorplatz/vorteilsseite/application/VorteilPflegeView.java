package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.VorteilArt;
import ch.sponsorplatz.vorteilsseite.domain.VorteilZielgruppe;

import java.time.LocalDate;
import java.util.UUID;

public record VorteilPflegeView(
        UUID id,
        VorteilArt art,
        String titel,
        String kurztext,
        VorteilZielgruppe zielgruppe,
        String hinweisPartnerin,
        String hinweisAnderswo,
        LocalDate gueltigBis,
        int position) {
}
