package ch.sponsorplatz.benutzer;

import ch.sponsorplatz.benutzer.oidc.SponsorplatzOidcUser;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TwoFaSecurityContextStoreLogTest {

    @Test
    @DisplayName("SSO-42: Protokollierung der Anmeldekontexte")
    void protokolliertBeiDebugUndTraceKeineAnmeldedaten() {
        String passwortAdresse = "passwort-anmeldung@example.test";
        String firmenAdresse = "firmenanmeldung@example.test";
        String subject = "subject-ohne-protokoll";
        TwoFaService twoFaService = mock(TwoFaService.class);
        when(twoFaService.istZweiterFaktorAktiv(passwortAdresse)).thenReturn(false);
        when(twoFaService.findStatusWennVorhanden(firmenAdresse))
                .thenReturn(Optional.of(new TwoFaService.TwoFaStatus(false, null, 0)));
        TwoFaSecurityContextStore store = new TwoFaSecurityContextStore(twoFaService);

        LoggerContext loggerContext = (LoggerContext) LoggerFactory.getILoggerFactory();
        Logger storeLogger = loggerContext.getLogger(TwoFaSecurityContextStore.class);
        Logger springLogger = loggerContext.getLogger(
                org.springframework.security.web.context.HttpSessionSecurityContextRepository.class);
        Level storeLevel = storeLogger.getLevel();
        Level springLevel = springLogger.getLevel();
        ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender = new ListAppender<>();
        appender.setContext(loggerContext);
        appender.start();
        storeLogger.addAppender(appender);
        springLogger.addAppender(appender);

        try {
            for (Level level : List.of(Level.DEBUG, Level.TRACE)) {
                storeLogger.setLevel(level);
                springLogger.setLevel(level);
                speichereKontext(store, UsernamePasswordAuthenticationToken.authenticated(
                        passwortAdresse, "credential", List.of(new SimpleGrantedAuthority("ROLE_USER"))));
                speichereKontext(store, firmenAuthentifizierung(firmenAdresse, subject));
            }

            List<String> protokoll = appender.list.stream()
                    .map(ch.qos.logback.classic.spi.ILoggingEvent::getFormattedMessage)
                    .toList();
            assertThat(protokoll)
                    .noneMatch(nachricht -> nachricht.contains(passwortAdresse)
                            || nachricht.contains(firmenAdresse)
                            || nachricht.contains(subject));
            verify(twoFaService, times(2)).istZweiterFaktorAktiv(passwortAdresse);
            verify(twoFaService, times(2)).findStatusWennVorhanden(firmenAdresse);
        } finally {
            storeLogger.detachAppender(appender);
            springLogger.detachAppender(appender);
            appender.stop();
            storeLogger.setLevel(storeLevel);
            springLogger.setLevel(springLevel);
        }
    }

    private static void speichereKontext(TwoFaSecurityContextStore store,
                                         org.springframework.security.core.Authentication authentication) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(new MockHttpSession());
        store.saveContext(context, request, new MockHttpServletResponse());
    }

    private static OAuth2AuthenticationToken firmenAuthentifizierung(String email, String subject) {
        Instant jetzt = Instant.now();
        OidcIdToken idToken = new OidcIdToken("id-token", jetzt, jetzt.plusSeconds(60),
                Map.of("iss", "https://issuer.example", "sub", subject,
                        "aud", List.of("client"), "iat", jetzt.getEpochSecond(),
                        "exp", jetzt.plusSeconds(60).getEpochSecond()));
        OidcUser providerUser = new DefaultOidcUser(
                List.of(new SimpleGrantedAuthority("ROLE_USER")), idToken, "sub");
        SponsorplatzOidcUser principal =
                new SponsorplatzOidcUser(providerUser.getAuthorities(), providerUser, email);
        return new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "provider");
    }
}
