package ch.sponsorplatz.anlass.application;

public interface AnlassCsrfPort {

    String erzeugeToken();

    boolean verbraucheToken(String token);
}
