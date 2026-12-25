package ch.sponsorplatz.anlass.application;

import java.util.UUID;

public record AnlassKontaktErgebnis(UUID leadId, String widerrufsToken) {
}
