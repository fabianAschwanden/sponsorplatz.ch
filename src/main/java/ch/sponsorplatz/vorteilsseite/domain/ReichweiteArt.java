package ch.sponsorplatz.vorteilsseite.domain;

public enum ReichweiteArt {
    AUFRUF,
    AUFRUF_QR,
    BERATUNGSANFRAGE;

    public static ReichweiteArt ausQrZusatz(String qrZusatz) {
        return "1".equals(qrZusatz) ? AUFRUF_QR : AUFRUF;
    }
}
