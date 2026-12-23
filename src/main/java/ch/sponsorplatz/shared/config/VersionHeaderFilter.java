package ch.sponsorplatz.shared.config;

import java.io.IOException;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Setzt auf dem Prüfpfad {@code /livez} den Header {@code X-App-Version} mit dem Commit des Images.
 *
 * <p>So prüfen Deploy und Rollback von aussen, welcher Stand läuft (Spec 01, Aufgabe 1.10). Der Wert
 * kommt aus der Umgebungsvariable {@code APP_VERSION}, die das Dockerfile beim Bauen setzt; nur kurze
 * Hex-Werte werden ausgegeben, sonst «unbekannt». Andere Pfade bekommen den Header nicht.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class VersionHeaderFilter implements Filter {

    static final String HEADER = "X-App-Version";
    static final String PFAD = "/livez";
    private static final Pattern GUELTIG = Pattern.compile("^[0-9a-f]{7,40}$");

    private final String version;

    public VersionHeaderFilter(@Value("${APP_VERSION:unbekannt}") String version) {
        this.version = version != null && GUELTIG.matcher(version).matches() ? version : "unbekannt";
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (request instanceof HttpServletRequest http && response instanceof HttpServletResponse antwort
                && PFAD.equals(http.getRequestURI())) {
            antwort.setHeader(HEADER, version);
        }
        chain.doFilter(request, response);
    }
}
