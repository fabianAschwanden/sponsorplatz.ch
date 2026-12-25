package ch.sponsorplatz.engagement.application;

import java.util.List;

public record CockpitAnsicht(List<CockpitZeile> zeilen, CockpitSumme summe, boolean kontakteAktiv) {

    public CockpitAnsicht {
        zeilen = List.copyOf(zeilen);
    }
}
