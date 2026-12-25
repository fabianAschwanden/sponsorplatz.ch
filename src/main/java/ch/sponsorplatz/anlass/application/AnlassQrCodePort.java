package ch.sponsorplatz.anlass.application;

public interface AnlassQrCodePort {

    byte[] erzeugePng(String inhalt);
}
