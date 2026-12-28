package ch.sponsorplatz.shared.config;

public final class LoginZwischenstand {

    public static final String ZWEITER_FAKTOR_AUTHENTIFIZIERUNG = "totp.pendingAuth";
    public static final String ZWEITER_FAKTOR_FEHLVERSUCHE = "totp.failureCount";

    private LoginZwischenstand() {
    }
}
