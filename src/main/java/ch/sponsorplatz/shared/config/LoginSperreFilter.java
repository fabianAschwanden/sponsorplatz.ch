package ch.sponsorplatz.shared.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Filter zur Anwendung des Pfadvergleichs wie Spring Security und zur
 * Reservierung von Login-Versuchen.
 */
public class LoginSperreFilter extends OncePerRequestFilter {

    public static final String PASSWORT_VERSUCH = LoginSperreFilter.class.getName() + ".passwortVersuch";

    private final LoginBruteForceSchutz bruteForceSchutz;

    public LoginSperreFilter(LoginBruteForceSchutz bruteForceSchutz) {
        this.bruteForceSchutz = bruteForceSchutz;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain chain) throws ServletException, IOException {
        if (!LoginRequestMatchers.LOGIN_POST.matches(request)) {
            chain.doFilter(request, response);
            return;
        }

        String email = request.getParameter("username");
        if (email == null || email.isBlank()) {
            chain.doFilter(request, response);
            return;
        }

        var versuch = bruteForceSchutz.passwortVersuchReservieren(email);
        if (versuch.isEmpty()) {
            LoginFailureHandler.entferneZweitenFaktorZwischenstand(request);
            long verbleibend = bruteForceSchutz.istGesperrt(email);
            response.sendRedirect(request.getContextPath() + "/login?gesperrt="
                    + (verbleibend > 0 ? verbleibend : LoginBruteForceSchutz.SPERRZEIT.toSeconds()));
            return;
        }

        LoginBruteForceSchutz.PasswortVersuch reservierung = versuch.orElseThrow();
        request.setAttribute(PASSWORT_VERSUCH, reservierung);
        try {
            chain.doFilter(request, response);
        } finally {
            bruteForceSchutz.passwortVersuchAbbrechen(reservierung);
        }
    }
}

