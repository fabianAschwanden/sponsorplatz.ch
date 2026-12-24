package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.VorteilArt;
import ch.sponsorplatz.vorteilsseite.domain.VorteilZielgruppe;

import java.time.LocalDate;

public record VorteilView(
        String anker,
        VorteilArt art,
        String titel,
        String kurztext,
        VorteilZielgruppe zielgruppe,
        String hinweisPartnerin,
        String hinweisAnderswo,
        LocalDate gueltigBis) {
}
