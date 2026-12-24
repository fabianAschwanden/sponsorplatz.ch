package ch.sponsorplatz.projekt;

import ch.sponsorplatz.organisation.VereinsSportart;

public record PaketsucheFilterChip(
        VereinsSportart sportart,
        String ort,
        String suchbegriffOhneFilter) {
}
