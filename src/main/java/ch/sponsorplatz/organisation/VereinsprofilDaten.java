package ch.sponsorplatz.organisation;

public record VereinsprofilDaten(VereinsSportart sportart, Integer mitgliederzahl) {

    public VereinsprofilDaten {
        if (mitgliederzahl != null && mitgliederzahl <= 0) {
            throw new IllegalArgumentException("Die Mitgliederzahl muss eine positive ganze Zahl sein.");
        }
    }
}
