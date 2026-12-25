package ch.sponsorplatz.vorteilsseite.application;

public record BeitragFotoUpload(String dateiname, String contentType, byte[] inhalt) {

    public BeitragFotoUpload {
        inhalt = inhalt == null ? null : inhalt.clone();
    }

    @Override
    public byte[] inhalt() {
        return inhalt == null ? null : inhalt.clone();
    }
}
