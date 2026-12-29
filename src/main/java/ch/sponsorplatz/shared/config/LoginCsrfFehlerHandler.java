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

    private final AccessDeniedHandler standardHandler = new AccessDeniedHandlerImpl();

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException exception) throws IOException, ServletException {
        boolean loginPfad = LoginRequestMatchers.LOGIN_POST.matches(request);
        boolean zweiterFaktorPfad = LoginRequestMatchers.ZWEITER_FAKTOR_POST.matches(request);
        if (!(exception instanceof CsrfException)
                || !(loginPfad || zweiterFaktorPfad)) {
            standardHandler.handle(request, response, exception);
            return;
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            response.sendRedirect("/dashboard");
            return;
        }

        if (zweiterFaktorPfad) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
        }

        response.sendRedirect(request.getContextPath() + "/login?abgelaufen");
    }
}
