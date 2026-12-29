package ch.sponsorplatz.benutzer;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.DeferredSecurityContext;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.context.HttpRequestResponseHolder;

/**
 * Verhindert, dass eine Anmeldung mit aktivierter 2FA vor dem Success-Handler
 * als vollständiger SecurityContext in der Sitzung landet.
 */
@Component
public class TwoFaSecurityContextStore implements SecurityContextRepository {

    private final TwoFaService twoFaService;
    private final HttpSessionSecurityContextRepository delegate = new HttpSessionSecurityContextRepository();
    private final AuthenticationTrustResolver trustResolver = new AuthenticationTrustResolverImpl();

    public TwoFaSecurityContextStore(TwoFaService twoFaService) {
        this.twoFaService = twoFaService;
    }

    @Override
    public DeferredSecurityContext loadDeferredContext(HttpServletRequest request) {
        return delegate.loadDeferredContext(request);
    }

    @Override
    public SecurityContext loadContext(HttpRequestResponseHolder requestResponseHolder) {
        return delegate.loadContext(requestResponseHolder);
    }

    @Override
    public void saveContext(SecurityContext context, HttpServletRequest request, HttpServletResponse response) {
        Authentication authentication = context.getAuthentication();
        if (istZweiterFaktorErforderlich(authentication)) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.removeAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
            }
            return;
        }
        HttpSession session = request.getSession(
                authentication != null && authentication.isAuthenticated()
                        && !trustResolver.isAnonymous(authentication));
        if (session == null) {
            return;
        }
        if (authentication == null || trustResolver.isAnonymous(authentication)) {
            session.removeAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        } else {
            session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
        }
    }

    @Override
    public boolean containsContext(HttpServletRequest request) {
        return delegate.containsContext(request);
    }

    private boolean istZweiterFaktorErforderlich(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || trustResolver.isAnonymous(authentication)) {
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
