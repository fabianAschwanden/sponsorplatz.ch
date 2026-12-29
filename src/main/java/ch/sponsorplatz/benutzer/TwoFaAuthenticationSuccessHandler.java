package ch.sponsorplatz.benutzer;

import ch.sponsorplatz.shared.config.LoginBruteForceSchutz;
import ch.sponsorplatz.shared.config.LoginZwischenstand;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.io.IOException;
import java.util.Optional;

/**
 * Erweitert {@link LoginSuccessHandler} um die 2-Faktor-Authentifizierungs-
 * Challenge (Phase 13.2 Slice B).
 *
 * <ul>
 *   <li>User hat <strong>2FA aktiv</strong>: führt die Brute-Force-Reset +
 *       Sprache-Sync-Buchhaltung weiter aus, stash dann die Authentication
 *       in der HTTP-Session unter {@link #SESSION_PENDING_AUTH}, leert den
 *       SecurityContext und leitet auf {@code /login/2fa} um.</li>
 *   <li>User <strong>ohne 2FA</strong>: regulärer Erfolgs-Redirect (saved
 *       request oder {@code /dashboard}).</li>
 * </ul>
 *
 * <p>Damit ist kein zusätzliches {@code ROLE_PRE_2FA} nötig: ein User der
 * von {@code /login/2fa} wegnavigiert ist einfach wieder anonym (SecurityContext
 * leer) und kommt nirgendwo rein.
 *
 * <p>Spec: {@code docs/bestand/specs/AUTH_2FA_TOTP.md} Slice B. Tests AUTH-2FA-10..11.
 */
public class TwoFaAuthenticationSuccessHandler extends LoginSuccessHandler {

    private static final Logger log = LoggerFactory.getLogger(TwoFaAuthenticationSuccessHandler.class);

    public static final String SESSION_PENDING_AUTH =
            LoginZwischenstand.ZWEITER_FAKTOR_AUTHENTIFIZIERUNG;
    public static final String SESSION_FAIL_COUNTER = LoginZwischenstand.ZWEITER_FAKTOR_FEHLVERSUCHE;

    private final TwoFaService twoFaService;

    public TwoFaAuthenticationSuccessHandler(LoginBruteForceSchutz bruteForceSchutz,
                                             AppUserRepository appUserRepository,
                                             TwoFaService twoFaService,
                                             SessionRegistry sessionRegistry) {
        super(bruteForceSchutz, appUserRepository, sessionRegistry);
        this.twoFaService = twoFaService;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication)
            throws IOException, ServletException {
        String email = authentication.getName();
        Optional<TwoFaService.TwoFaStatus> oidcStatus = authentication.getPrincipal() instanceof OidcUser
                ? twoFaService.findStatusWennVorhanden(email)
                : Optional.empty();
        if (authentication.getPrincipal() instanceof OidcUser && oidcStatus.isEmpty()) {
            lehneOidcAnmeldungAb(request, response);
            return;
        }
        if (!kontoIstAktiv(email)) {
            lehneAnmeldungAb(request, response);
            return;
        }
        postLoginBookkeeping(authentication, response);

        TwoFaService.TwoFaStatus status = oidcStatus.orElseGet(() -> twoFaService.findStatus(email));
        if (status.aktiv()) {
            HttpSession session = request.getSession(true);
            sessionRegistry.removeSessionInformation(session.getId());
            session.setAttribute(SESSION_PENDING_AUTH, authentication);
            session.removeAttribute(SESSION_FAIL_COUNTER);
            SecurityContextHolder.clearContext();
            log.debug("2FA-Challenge erforderlich — Redirect /login/2fa");
            response.sendRedirect(request.getContextPath() + "/login/2fa");
            return;
        }

        super.onAuthenticationSuccess(request, response, authentication);
    }

    private void lehneOidcAnmeldungAb(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession(false);
        if (session != null) {
            sessionRegistry.removeSessionInformation(session.getId());
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        log.warn("OIDC-Anmeldung abgelehnt: Konto für zweiten Faktor nicht gefunden.");
        response.sendRedirect(request.getContextPath() + "/login?error");
    }
}
