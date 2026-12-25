package ch.sponsorplatz.vorteilsseite.application;

import java.util.UUID;

public record PartnerbetriebView(
        UUID id,
        String name,
        String ort,
        String vorteil,
        String link,
        UUID organisationId) {
}
