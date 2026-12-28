package ch.sponsorplatz.shared.config;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.csrf.CsrfException;

import java.io.IOException;

public class LoginCsrfFehlerHandler implements AccessDeniedHandler {

    private static final String LOGIN_PFAD = "/login";
    private static final String ZWEITER_FAKTOR_PFAD = "/login/2fa";

    private final AccessDeniedHandler standardHandler = new AccessDeniedHandlerImpl();

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException exception) throws IOException, ServletException {
        String pfad = request.getRequestURI().substring(request.getContextPath().length());
        if (!(exception instanceof CsrfException)
                || !"POST".equals(request.getMethod())
                || !(LOGIN_PFAD.equals(pfad) || ZWEITER_FAKTOR_PFAD.equals(pfad))) {
            standardHandler.handle(request, response, exception);
            return;
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            response.sendRedirect("/dashboard");
            return;
        }

        if (ZWEITER_FAKTOR_PFAD.equals(pfad)) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
        }

        response.sendRedirect("/login?abgelaufen");
    }
}
