package ch.sponsorplatz.benutzer;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;

/**
 * Verhindert, dass eine Anmeldung mit aktivierter 2FA vor dem Success-Handler
 * als vollständiger SecurityContext in der Sitzung landet.
 */
@Component
public class TwoFaSecurityContextStore extends HttpSessionSecurityContextRepository {

    private final TwoFaService twoFaService;

    public TwoFaSecurityContextStore(TwoFaService twoFaService) {
        this.twoFaService = twoFaService;
    }

    @Override
    public void saveContext(SecurityContext context, HttpServletRequest request, HttpServletResponse response) {
        Authentication authentication = context.getAuthentication();
        if (istZweiterFaktorErforderlich(authentication)) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.removeAttribute(SPRING_SECURITY_CONTEXT_KEY);
            }
            return;
        }
        super.saveContext(context, request, response);
    }

    private boolean istZweiterFaktorErforderlich(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return false;
        }
        if (authentication.getPrincipal() instanceof OidcUser) {
            return twoFaService.findStatusWennVorhanden(authentication.getName())
                    .map(TwoFaService.TwoFaStatus::aktiv)
                    .orElse(true);
        }
        return twoFaService.istZweiterFaktorAktiv(authentication.getName());
    }
}
