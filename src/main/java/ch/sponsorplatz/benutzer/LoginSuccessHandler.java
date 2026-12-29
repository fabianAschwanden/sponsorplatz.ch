package ch.sponsorplatz.benutzer;

import java.io.IOException;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;

import ch.sponsorplatz.shared.config.LoginBruteForceSchutz;
import ch.sponsorplatz.shared.config.LoginRequestMatchers;
import ch.sponsorplatz.shared.config.LoginSperreFilter;

/**
 * Custom Success-Handler: respektiert {@code savedRequest} — wenn der User
 * auf eine geschützte Seite (z.B. {@code /organisationen/x}) wollte und auf
 * {@code /login} umgeleitet wurde, landet er nach dem Login wieder dort.
 * Ohne savedRequest fällt er auf {@code /dashboard} zurück.
 *
 * <p>Liegt im Paket {@code benutzer/}, weil er User-Daten (Sprache aus
 * {@link AppUser}) liest. {@code shared/} darf nicht auf Feature-Pakete
 * zeigen (ARCH-07); deshalb wandert der Handler hierher, und
 * {@link BenutzerSecurityConfig} definiert das Bean.
 */
public class LoginSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler {

    private final LoginBruteForceSchutz bruteForceSchutz;
    private final AppUserRepository appUserRepository;
    protected final SessionRegistry sessionRegistry;

    public LoginSuccessHandler(LoginBruteForceSchutz bruteForceSchutz,
            AppUserRepository appUserRepository,
            SessionRegistry sessionRegistry) {
        setDefaultTargetUrl("/dashboard");
        this.bruteForceSchutz = bruteForceSchutz;
        this.appUserRepository = appUserRepository;
        this.sessionRegistry = sessionRegistry;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) throws IOException, ServletException {
        if (!passwortVersuchAbschliessen(request, response)) {
            return;
        }
        if (!kontoIstAktiv(authentication.getName())) {
            lehneAnmeldungAb(request, response);
            return;
        }
        postLoginBookkeeping(authentication, response);
        super.onAuthenticationSuccess(request, response, authentication);
    }

    protected final boolean kontoIstAktiv(String email) {
        return appUserRepository == null
                || appUserRepository.findByEmail(email).map(AppUser::isAktiv).orElse(false);
    }

    protected final boolean passwortVersuchAbschliessen(HttpServletRequest request,
                                                        HttpServletResponse response) throws IOException {
        Object objekt = request.getAttribute(LoginSperreFilter.PASSWORT_VERSUCH);
        if (!(objekt instanceof LoginBruteForceSchutz.PasswortVersuch versuch)) {
            return !LoginRequestMatchers.LOGIN_POST.matches(request);
        }
        if (bruteForceSchutz.passwortErfolgAbschliessen(versuch)) {
            return true;
        }
        var session = request.getSession(false);
        if (session != null) {
            sessionRegistry.removeSessionInformation(session.getId());
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        long verbleibend = bruteForceSchutz.istGesperrt(request.getParameter("username"));
        response.sendRedirect(request.getContextPath() + "/login?gesperrt="
                + (verbleibend > 0 ? verbleibend : LoginBruteForceSchutz.SPERRZEIT.toSeconds()));
        return false;
    }

    protected final void lehneAnmeldungAb(HttpServletRequest request,
                                          HttpServletResponse response) throws IOException {
        var session = request.getSession(false);
        if (session != null) {
            sessionRegistry.removeSessionInformation(session.getId());
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        response.sendRedirect(request.getContextPath() + "/login?error");
    }

    /**
     * Hook für Subklassen: setzt Brute-Force-Zähler zurück + sync Sprache.
     * Wird auch von der 2FA-Variante aufgerufen, bevor die Authentication
     * für den 2.-Faktor-Schritt stashed wird.
     */
    protected final void postLoginBookkeeping(Authentication authentication, HttpServletResponse response) {
        synchronisiereSprache(authentication, response);
    }

    private void synchronisiereSprache(Authentication auth, HttpServletResponse response) {
        if (appUserRepository == null) {
            return;
        }
        appUserRepository.findByEmail(auth.getName()).ifPresent(user -> {
            String sprache = user.getSprache();
            if (sprache != null && !sprache.isBlank()) {
                Cookie langCookie = new Cookie("lang", sprache.replace('_', '-'));
                langCookie.setPath("/");
                langCookie.setMaxAge(365 * 24 * 60 * 60);
                langCookie.setHttpOnly(false); // JS-Zugriff moeglich fuer UI
                response.addCookie(langCookie);
            }
        });
    }
}
