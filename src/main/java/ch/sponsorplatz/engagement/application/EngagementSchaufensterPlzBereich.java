package ch.sponsorplatz.engagement.application;

public record EngagementSchaufensterPlzBereich(int von, int bis) {
    public boolean umfasst(String plz) {
        if (plz == null || !plz.matches("[1-9][0-9]{3}")) {
            return false;
        }
        int wert = Integer.parseInt(plz);
        return wert >= von && wert <= bis;
    }
}
