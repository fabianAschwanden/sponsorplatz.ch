package ch.sponsorplatz.vorteilsseite.application;

public interface VorteilsseitePdfPort {

    byte[] erzeugePlakat(VorteilsseiteTeilenKitView kit);
}
