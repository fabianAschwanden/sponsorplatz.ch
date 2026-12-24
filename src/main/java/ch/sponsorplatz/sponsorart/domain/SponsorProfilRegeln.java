package ch.sponsorplatz.sponsorart.domain;

import java.util.Set;
import java.util.UUID;

public final class SponsorProfilRegeln {

    private SponsorProfilRegeln() {
    }

    public static void validiere(
            UUID sponsorId, SponsorArt art, UUID markeId, Set<UUID> marktgebiete) {
        Set<UUID> regionen = marktgebiete == null ? Set.of() : marktgebiete;
        if (art == SponsorArt.AGENTUR) {
            if (markeId == null) {
                throw new IllegalArgumentException("Eine Agentur muss eine Marke angeben.");
            }
            if (markeId.equals(sponsorId)) {
                throw new IllegalArgumentException("Eine Marke kann nicht ihre eigene Agentur sein.");
            }
            if (regionen.isEmpty()) {
                throw new IllegalArgumentException("Eine Agentur muss mindestens eine Region angeben.");
            }
            return;
        }
        if (markeId != null || !regionen.isEmpty()) {
            throw new IllegalArgumentException("Marke und Marktgebiet lassen sich nur für eine Agentur erfassen.");
        }
    }

    public static void pruefeProgrammTeilnahme(
            SponsorArt art, UUID eigeneMarkeId, UUID programmMarkeId, boolean aktiv) {
        if (art != SponsorArt.AGENTUR && art != SponsorArt.LOKALER_PARTNER) {
            throw new IllegalArgumentException("Nur Agenturen und lokale Partner können an Programmen teilnehmen.");
        }
        if (!aktiv) {
            throw new IllegalArgumentException("An einem inaktiven Programm kann nicht teilgenommen werden.");
        }
        if (art == SponsorArt.AGENTUR && !programmMarkeId.equals(eigeneMarkeId)) {
            throw new IllegalArgumentException("Eine Agentur kann nur an Programmen ihrer eigenen Marke teilnehmen.");
        }
    }
}
