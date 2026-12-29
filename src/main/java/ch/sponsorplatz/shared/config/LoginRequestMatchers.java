package ch.sponsorplatz.shared.config;

import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

public final class LoginRequestMatchers {

    public static final RequestMatcher LOGIN_POST = new AntPathRequestMatcher("/login", "POST");
    public static final RequestMatcher ZWEITER_FAKTOR_POST =
            new AntPathRequestMatcher("/login/2fa", "POST");
    public static final RequestMatcher API_PFADE = new AntPathRequestMatcher("/api/**");

    private LoginRequestMatchers() {
    }
}
