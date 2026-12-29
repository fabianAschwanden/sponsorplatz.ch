package ch.sponsorplatz.benutzer;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.RegisterSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Installiert nach erfolgreichem zweiten Faktor die vollständige Anmeldung:
 * Sitzungs-ID und CSRF-Token werden erneuert, die Sitzung wird registriert und
 * der SecurityContext für Folge-Requests gespeichert.
 *
 * <p>Die Sitzungsstrategie entspricht den Schutzmassnahmen beim regulären
 * Login. Der Context-Speicher ist hier bewusst der Standard-Speicher, damit
 * der nun abgeschlossene zweite Faktor nicht erneut zurückgehalten wird.
 */
@Component
public class TwoFaLoginSession {

    private final SecurityContextRepository sessionStore = new HttpSessionSecurityContextRepository();
    private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
    private final SessionRegistry sessionRegistry;

    public TwoFaLoginSession(SessionRegistry sessionRegistry) {
        this.sessionRegistry = sessionRegistry;
        this.sessionAuthenticationStrategy = new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(),
                new RegisterSessionAuthenticationStrategy(sessionRegistry),
                new CsrfAuthenticationStrategy(new HttpSessionCsrfTokenRepository())));
    }

    public void installAuthentication(Authentication authentication,
                                      HttpServletRequest request,
                                      HttpServletResponse response) {
        sessionAuthenticationStrategy.onAuthentication(authentication, request, response);
        SecurityContext ctx = SecurityContextHolder.createEmptyContext();
        ctx.setAuthentication(authentication);
        SecurityContextHolder.setContext(ctx);
        sessionStore.saveContext(ctx, request, response);
    }

    public void beendeSitzung(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            sessionRegistry.removeSessionInformation(session.getId());
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
    }
}
