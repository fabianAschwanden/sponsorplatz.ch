package ch.sponsorplatz.vorteilsseite.application;

import java.util.UUID;

public record VorteilsseiteOrganisation(UUID id, String slug, String name, boolean verein) {
}
