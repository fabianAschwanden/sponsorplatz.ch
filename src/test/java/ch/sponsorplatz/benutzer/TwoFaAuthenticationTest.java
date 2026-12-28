package ch.sponsorplatz.benutzer;

import ch.sponsorplatz.benutzer.oidc.SponsorplatzOidcUser;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Prüfungen mit der echten Security-Filterkette; AUTH-2FA-S-15..21 und
 * SSO-32..33, AUTH_2FA_TOTP.md Slice B.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@TestPropertySource(properties =
        "spring.datasource.url=jdbc:h2:mem:sponsorplatz-2fa-auth;MODE=PostgreSQL;"
                + "DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
class TwoFaAuthenticationTest {

    private static final String PASSWORT = "Test-Passwort-2026!";

    @Autowired private MockMvc mockMvc;
    @Autowired private AppUserRepository benutzer;
    @Autowired private PasswordEncoder passwortEncoder;
    @Autowired private TotpService totpService;
    @Autowired private SessionRegistry sessionRegistry;
    @Autowired private TwoFaSecurityContextStore securityContextStore;
    @Autowired private TwoFaAuthenticationSuccessHandler loginSuccessHandler;

    private AppUser testKonto;
    private MockHttpSession sitzung;

    @AfterEach
    void aufraeumen() {
        if (sitzung != null && !sitzung.isInvalid()) {
            sitzung.invalidate();
        }
        if (testKonto != null) {
            sessionRegistry.getAllPrincipals().stream()
                    .filter(principal -> principal instanceof UserDetails details
                                    && details.getUsername().equals(testKonto.getEmail())
                            || principal instanceof OidcUser oidcUser
                                    && oidcUser.getName().equals(testKonto.getEmail()))
                    .forEach(principal -> sessionRegistry.getAllSessions(principal, false)
                            .forEach(info -> sessionRegistry.removeSessionInformation(info.getSessionId())));
            benutzer.delete(testKonto);
        }
    }

    @Test
    @DisplayName("AUTH-2FA-S-15: Passwortschritt bleibt bis zum Code nicht angemeldet")
    void anmeldeSchrittMitAktiverZweiFaktorAuthentifizierungSpeichertKeinenSecurityContext() throws Exception {
        testKonto = neuesKonto(true);
        sitzung = new MockHttpSession();

        mockMvc.perform(post("/login")
                        .session(sitzung)
                        .param("username", testKonto.getEmail())
                        .param("password", PASSWORT)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login/2fa"));

        assertThat(sitzung.getAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH)).isNotNull();
        assertThat(sitzung.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNull();
        assertThat(sessionRegistry.getSessionInformation(sitzung.getId())).isNull();

        for (String pfad : new String[]{"/dashboard", "/admin",
                "/organisationen/beispiel/bearbeiten"}) {
            mockMvc.perform(get(pfad).session(sitzung))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrlPattern("**/login"));
        }

        mockMvc.perform(post("/organisationen/beispiel/bearbeiten")
                        .session(sitzung)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @DisplayName("AUTH-2FA-S-16: Erfolgreicher Code erneuert Sitzung und CSRF-Token")
    void erfolgreicherZweiterSchrittWechseltSitzungUndRegistriertSie() throws Exception {
        testKonto = neuesKonto(true);
        sitzung = starteZweiFaktorAnmeldung();
        String alteSitzungsId = sitzung.getId();
        mockMvc.perform(get("/login/2fa").session(sitzung))
                .andExpect(status().isOk());
        CsrfToken csrfVorher = ladeCsrfToken(sitzung);
        String code = totpService.generateCodeFor(testKonto.getTotpSecret(), Instant.now().getEpochSecond());

        mockMvc.perform(post("/login/2fa")
                        .session(sitzung)
                        .param("code", code)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));

        assertThat(sitzung.getId()).isNotEqualTo(alteSitzungsId);
        assertThat(sessionRegistry.getSessionInformation(alteSitzungsId)).isNull();
        assertThat(ladeCsrfToken(sitzung)).isNull();

        Object gespeicherterKontext =
                sitzung.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(gespeicherterKontext).isInstanceOf(SecurityContext.class);
        assertThat(((SecurityContext) gespeicherterKontext).getAuthentication().getName())
                .isEqualTo(testKonto.getEmail());

        var sitzungsInformation = sessionRegistry.getSessionInformation(sitzung.getId());
        assertThat(sitzungsInformation).isNotNull();
        Object principal = sessionRegistry.getAllPrincipals().stream()
                .filter(p -> p instanceof UserDetails details
                        && details.getUsername().equals(testKonto.getEmail()))
                .findFirst()
                .orElseThrow();
        assertThat(sessionRegistry.getAllSessions(principal, false))
                .extracting(SessionInformation::getSessionId)
                .containsExactly(sitzung.getId());

        mockMvc.perform(get("/login").session(sitzung))
                .andExpect(status().isOk());
        CsrfToken csrfNachher = ladeCsrfToken(sitzung);
        assertThat(csrfVorher).isNotNull();
        assertThat(csrfNachher).isNotNull();
        assertThat(csrfNachher.getToken()).isNotEqualTo(csrfVorher.getToken());
    }

    @Test
    @DisplayName("AUTH-2FA-S-17: Falsche Codes sperren nach fünf Versuchen die Sitzung")
    void falscherCodeBleibtAnonymUndFuenfterFehlversuchBeendetSitzung() throws Exception {
        testKonto = neuesKonto(true);
        sitzung = starteZweiFaktorAnmeldung();
        String falscherCode = falscherCode();

        for (int versuch = 1; versuch <= 5; versuch++) {
            MvcResult ergebnis = mockMvc.perform(post("/login/2fa")
                            .session(sitzung)
                            .param("code", falscherCode)
                            .with(csrf()))
                    .andExpect(status().is3xxRedirection())
                    .andReturn();
            if (versuch < 5) {
                assertThat(ergebnis.getResponse().getRedirectedUrl()).isEqualTo("/login/2fa?error");
                assertThat(sitzung.getAttribute(
                        HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNull();
            } else {
                assertThat(ergebnis.getResponse().getRedirectedUrl())
                        .isEqualTo("/login?error=2fa_locked");
                assertThat(sitzung.isInvalid()).isTrue();
            }
        }
    }

    @Test
    @DisplayName("AUTH-2FA-S-18: Backup-Code schliesst den zweiten Schritt ab")
    void backupCodeSchliesstDenZweitenSchrittAb() throws Exception {
        TotpService.BackupCodeBatch codes = totpService.generateBackupCodes();
        testKonto = neuesKonto(true, codes);
        sitzung = starteZweiFaktorAnmeldung();

        mockMvc.perform(post("/login/2fa")
                        .session(sitzung)
                        .param("code", codes.codes().getFirst())
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));

        assertThat(sitzung.getId()).isNotBlank();
        assertThat(sessionRegistry.getSessionInformation(sitzung.getId())).isNotNull();
        assertThat(TotpService.parseHashedCodes(
                benutzer.findById(testKonto.getId()).orElseThrow().getTotpBackupCodesHashed()))
                .hasSize(9);
    }

    @Test
    @DisplayName("AUTH-2FA-S-19: CSRF-Fehler während der Challenge verwirft die Anmeldung")
    void csrfFehlerWaerendDerWartendenAnmeldungLeitetZurAnmeldung() throws Exception {
        testKonto = neuesKonto(true);
        sitzung = starteZweiFaktorAnmeldung();

        mockMvc.perform(post("/login/2fa")
                        .session(sitzung)
                        .param("code", "123456")
                        .with(csrf().useInvalidToken()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?abgelaufen"));

        assertThat(sitzung.isInvalid()).isTrue();
    }

    @Test
    @DisplayName("AUTH-2FA-S-20: Login ohne zweiten Faktor behält das gespeicherte Ziel")
    void kontoOhneZweiFaktorWirdMitGespeichertemZielWieBisherAngemeldet() throws Exception {
        testKonto = neuesKonto(false);
        sitzung = new MockHttpSession();

        mockMvc.perform(get("/organisationen/beispiel/bearbeiten").session(sitzung))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));

        mockMvc.perform(post("/login")
                        .session(sitzung)
                        .param("username", testKonto.getEmail())
                        .param("password", PASSWORT)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/organisationen/beispiel/bearbeiten?continue"));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"geändert", "gross-kleinschreibung"})
    @DisplayName("SSO-32: Abweichende Provider-Adresse verlangt Code und meldet das gespeicherte Konto an")
    void oidcMitAbweichenderAdresseBleibtBisZumZweitenFaktorAnonym(String variante) throws Exception {
        testKonto = neuesKonto(true);
        String providerEmail = variante.equals("geändert")
                ? "neu-beim-anbieter@example.ch"
                : testKonto.getEmail().toUpperCase(java.util.Locale.ROOT);
        Authentication authentication = oidcAuthentication(testKonto.getEmail(), providerEmail);
        sitzung = new MockHttpSession();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(sitzung);
        MockHttpServletResponse response = new MockHttpServletResponse();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);

        securityContextStore.saveContext(context, request, response);
        assertThat(sitzung.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNull();

        loginSuccessHandler.onAuthenticationSuccess(request, response, authentication);

        assertThat(response.getRedirectedUrl()).isEqualTo("/login/2fa");
        assertThat(sitzung.getAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH))
                .isInstanceOf(Authentication.class);
        assertThat(((Authentication) sitzung.getAttribute(
                TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH)).getName())
                .isEqualTo(testKonto.getEmail());

        String code = totpService.generateCodeFor(testKonto.getTotpSecret(), Instant.now().getEpochSecond());
        mockMvc.perform(post("/login/2fa")
                        .session(sitzung)
                        .param("code", code)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));

        SecurityContext angemeldeterKontext = (SecurityContext) sitzung.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(angemeldeterKontext.getAuthentication().getName()).isEqualTo(testKonto.getEmail());
        Object principal = sessionRegistry.getAllPrincipals().stream()
                .filter(p -> p instanceof OidcUser oidcUser && oidcUser.getName().equals(testKonto.getEmail()))
                .findFirst()
                .orElseThrow();
        assertThat(sessionRegistry.getAllSessions(principal, false))
                .extracting(SessionInformation::getSessionId)
                .containsExactly(sitzung.getId());
    }

    @Test
    @DisplayName("AUTH-2FA-S-21: OIDC ohne lokales Konto wird auch bei fehlendem 2FA-Status abgelehnt")
    void oidcOhneLokalemKontoWirdNichtAngemeldet() throws Exception {
        Authentication authentication = oidcAuthentication(
                "unbekannt@example.ch", "unbekannt@example.ch");
        sitzung = new MockHttpSession();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(sitzung);
        MockHttpServletResponse response = new MockHttpServletResponse();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);

        securityContextStore.saveContext(context, request, response);
        assertThat(sitzung.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNull();

        loginSuccessHandler.onAuthenticationSuccess(request, response, authentication);

        assertThat(response.getRedirectedUrl()).isEqualTo("/login?error");
        assertThat(sitzung.isInvalid()).isTrue();
    }

    @Test
    @DisplayName("SSO-33: Konto ohne zweiten Faktor wird mit identischer Adresse unverändert angemeldet")
    void oidcOhneZweitenFaktorBleibtUnveraendert() throws Exception {
        testKonto = neuesKonto(false);
        Authentication authentication = oidcAuthentication(testKonto.getEmail(), testKonto.getEmail());
        sitzung = new MockHttpSession();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(sitzung);
        MockHttpServletResponse response = new MockHttpServletResponse();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);

        securityContextStore.saveContext(context, request, response);
        loginSuccessHandler.onAuthenticationSuccess(request, response, authentication);

        assertThat(response.getRedirectedUrl()).isEqualTo("/dashboard");
        SecurityContext gespeicherterKontext = (SecurityContext) sitzung.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(gespeicherterKontext.getAuthentication().getName()).isEqualTo(testKonto.getEmail());
        assertThat(sitzung.getAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH)).isNull();
    }

    private Authentication oidcAuthentication(String gespeicherteEmail, String providerEmail) {
        Instant jetzt = Instant.now();
        OidcIdToken token = new OidcIdToken("test-id-token", jetzt, jetzt.plusSeconds(300),
                Map.of("iss", "https://issuer.example", "sub", "test-subject",
                        "aud", List.of("test-client"), "iat", jetzt.getEpochSecond(),
                        "exp", jetzt.plusSeconds(300).getEpochSecond(), "email", providerEmail));
        OidcUser providerUser = new DefaultOidcUser(
                List.of(new SimpleGrantedAuthority("ROLE_USER")), token, "sub");
        OidcUser principal = new SponsorplatzOidcUser(
                providerUser.getAuthorities(), providerUser, gespeicherteEmail);
        return new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "test");
    }

    private MockHttpSession starteZweiFaktorAnmeldung() throws Exception {
        sitzung = new MockHttpSession();
        mockMvc.perform(post("/login")
                        .session(sitzung)
                        .param("username", testKonto.getEmail())
                        .param("password", PASSWORT)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login/2fa"));
        return sitzung;
    }

    private AppUser neuesKonto(boolean mitZweiFaktor) {
        return neuesKonto(mitZweiFaktor, null);
    }

    private AppUser neuesKonto(boolean mitZweiFaktor, TotpService.BackupCodeBatch backupCodes) {
        AppUser konto = new AppUser();
        konto.setEmail("auth-2fa-" + UUID.randomUUID() + "@e2e.test");
        konto.setAnzeigename("Beispiel Person");
        konto.setPasswortHash(passwortEncoder.encode(PASSWORT));
        konto.setEmailVerifiziert(true);
        konto.setPlatformRolle(PlatformRolle.PLATFORM_ADMIN);
        if (mitZweiFaktor) {
            konto.setTotpSecret(totpService.generateSecret());
            konto.setTotpAktiviertAm(Instant.now());
            konto.setTotpBackupCodesHashed(backupCodes == null ? "[]" : backupCodes.hashedJson());
        }
        return benutzer.saveAndFlush(konto);
    }

    private CsrfToken ladeCsrfToken(HttpSession session) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        return new HttpSessionCsrfTokenRepository().loadToken(request);
    }

    private String falscherCode() {
        for (int code = 0; code < 1_000_000; code++) {
            String kandidat = "%06d".formatted(code);
            if (!totpService.verifyCode(testKonto.getTotpSecret(), kandidat)) {
                return kandidat;
            }
        }
        throw new AssertionError("Es konnte kein ungültiger Prüfcode ermittelt werden.");
    }
}
