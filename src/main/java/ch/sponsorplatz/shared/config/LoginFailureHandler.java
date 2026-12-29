package ch.sponsorplatz.shared.config;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;

import java.io.IOException;

/**
 * Custom Failure-Handler: registriert Fehlversuche im Brute-Force-Schutz.
 * Nur technische Fehler zählen nicht, damit alle Adressen nach aussen gleich antworten.
 */
public class LoginFailureHandler extends SimpleUrlAuthenticationFailureHandler {

    private final LoginBruteForceSchutz bruteForceSchutz;

    public LoginFailureHandler(LoginBruteForceSchutz bruteForceSchutz) {
        super("/login?error");
        this.bruteForceSchutz = bruteForceSchutz;
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request,
                                         HttpServletResponse response,
                                         AuthenticationException exception) throws IOException, ServletException {
        entferneZweitenFaktorZwischenstand(request);
        Object objekt = request.getAttribute(LoginSperreFilter.PASSWORT_VERSUCH);
        if (objekt instanceof LoginBruteForceSchutz.PasswortVersuch versuch) {
            if (exception instanceof AuthenticationServiceException) {
                bruteForceSchutz.passwortVersuchAbbrechen(versuch);
            } else {
                bruteForceSchutz.passwortFehlversuchAbschliessen(versuch);
            }
        }
        super.onAuthenticationFailure(request, response, exception);
    }

    static void entferneZweitenFaktorZwischenstand(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.removeAttribute(LoginZwischenstand.ZWEITER_FAKTOR_AUTHENTIFIZIERUNG);
        }
    }
}

