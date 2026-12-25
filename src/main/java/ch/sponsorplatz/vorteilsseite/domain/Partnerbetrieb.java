package ch.sponsorplatz.vorteilsseite.domain;

import java.net.URI;
import java.util.Objects;
import java.util.UUID;

public record Partnerbetrieb(
        UUID id,
        UUID vorteilsseiteId,
        String name,
        String ort,
        String vorteil,
        String link,
        UUID organisationId) {

    public Partnerbetrieb {
        Objects.requireNonNull(id);
        Objects.requireNonNull(vorteilsseiteId);
        name = pflichtfeld(name, 120);
        ort = pflichtfeld(ort, 120);
        vorteil = pflichtfeld(vorteil, 500);
        link = link == null || link.isBlank() ? null : link.strip();
        if (link != null && !istSichererLink(link)) {
            throw new IllegalArgumentException("Der Link muss eine gültige HTTPS-Adresse sein.");
        }
    }

    public static boolean istSichererLink(String link) {
        if (link == null || link.isBlank()) {
            return true;
        }
        try {
            if (!link.equals(link.strip())) {
                return false;
            }
            URI adresse = URI.create(link);
            return adresse.isAbsolute()
                    && "https".equalsIgnoreCase(adresse.getScheme())
                    && adresse.getHost() != null
                    && !adresse.getHost().isBlank()
                    && adresse.getUserInfo() == null;
        } catch (IllegalArgumentException fehler) {
            return false;
        }
    }

    private static String pflichtfeld(String wert, int maxLaenge) {
        if (wert == null || wert.isBlank() || wert.strip().length() > maxLaenge) {
            throw new IllegalArgumentException("Name, Ort und Vorteil müssen ausgefüllt sein.");
        }
        return wert.strip();
    }
}
