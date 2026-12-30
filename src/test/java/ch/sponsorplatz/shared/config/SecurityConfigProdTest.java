package ch.sponsorplatz.shared.config;

import ch.sponsorplatz.admin.AdminDashboardController;
import ch.sponsorplatz.admin.AdminService;
import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.BenutzerSecurityConfig;
import ch.sponsorplatz.benutzer.LoginController;
import ch.sponsorplatz.benutzer.SponsorplatzUserDetailsService;
import ch.sponsorplatz.benutzer.TwoFaAuthenticationSuccessHandler;
import ch.sponsorplatz.benutzer.TwoFaLoginController;
import ch.sponsorplatz.benutzer.TwoFaLoginSession;
import ch.sponsorplatz.benutzer.TwoFaSecurityContextStore;
import ch.sponsorplatz.benutzer.VerifikationsController;
import ch.sponsorplatz.benutzer.VerifikationsService;
import ch.sponsorplatz.benutzer.oidc.SponsorplatzOidcUser;
import ch.sponsorplatz.benutzer.TwoFaService;
import ch.sponsorplatz.engagement.EngagementService;
import ch.sponsorplatz.home.HomeController;
import ch.sponsorplatz.vorteilsseite.adapter.in.web.VorteilsseiteOeffentlichController;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBasisAdressePort;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungsAnzeige;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungsLeadErgebnis;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeitragService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseitePartnerbetriebService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteReichweiteService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.oauth2.client.web.OAuth2LoginAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.util.Optional;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {LoginController.class, TwoFaLoginController.class, AdminDashboardController.class,
        HomeController.class, VorteilsseiteOeffentlichController.class, VerifikationsController.class})
@Import({SecurityConfig.class, BenutzerSecurityConfig.class, TwoFaSecurityContextStore.class,
        SecurityConfigProdTest.OidcClientConfig.class})
@ActiveProfiles("prod")
@TestPropertySource(properties = "sponsorplatz.funktion.kontakte=true")
class SecurityConfigProdTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FilterChainProxy securityFilterChain;

    @Autowired
    private TwoFaAuthenticationSuccessHandler loginSuccessHandler;

    @Autowired
    private TwoFaSecurityContextStore securityContextStore;

    @Autowired
    private LoginBruteForceSchutz loginBruteForceSchutz;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private SponsorplatzUserDetailsService userDetailsService;

    @MockitoBean
    private VerifikationsService verifikationsService;

    @MockitoBean
    private AppUserRepository appUserRepository;

    @MockitoBean
    private TwoFaService twoFaService;

    @MockitoBean
    private EngagementService engagementService;

    @MockitoBean
    private TwoFaLoginSession loginSession;

    @MockitoBean
    private AdminService adminService;

    @MockitoBean
    private VorteilsseiteService vorteilsseiteService;

    @MockitoBean
    private VorteilsseiteBeratungService vorteilsseiteBeratungService;

    @MockitoBean
    private VorteilsseiteBeitragService vorteilsseiteBeitragService;

    @MockitoBean
    private VorteilsseitePartnerbetriebService vorteilsseitePartnerbetriebService;

    @MockitoBean
    private VorteilsseiteReichweiteService vorteilsseiteReichweiteService;

    @MockitoBean
    private VorteilsseiteBasisAdressePort vorteilsseiteBasisAdressePort;

    @BeforeEach
    void setzeStandardantworten() {
        when(twoFaService.findStatus(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(new TwoFaService.TwoFaStatus(false, null, 0));
        when(twoFaService.istZweiterFaktorAktiv(org.mockito.ArgumentMatchers.anyString())).thenReturn(false);
        when(twoFaService.findStatusWennVorhanden(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(Optional.empty());
        when(appUserRepository.findByEmail(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(Optional.empty());
    }

    @Test
    void alteAdressenLeitenImProdProfilOhneAnmeldungDauerhaftWeiterUndBehaltenDieAbfrage() throws Exception {
        for (var weiterleitung : Map.of(
                "/index.html", "/",
                "/kunde/index.html", "/kunde/").entrySet()) {
            mockMvc.perform(get(weiterleitung.getKey()))
                    .andExpect(status().isMovedPermanently())
                    .andExpect(header().string("Location", weiterleitung.getValue()));
            mockMvc.perform(get(weiterleitung.getKey()).queryParam("quelle", "verein"))
                    .andExpect(status().isMovedPermanently())
                    .andExpect(header().string("Location", weiterleitung.getValue() + "?quelle=verein"));
            mockMvc.perform(head(weiterleitung.getKey()))
                    .andExpect(status().isMovedPermanently())
                    .andExpect(header().string("Location", weiterleitung.getValue()));
            mockMvc.perform(head(weiterleitung.getKey()).queryParam("quelle", "verein"))
                    .andExpect(status().isMovedPermanently())
                    .andExpect(header().string("Location", weiterleitung.getValue() + "?quelle=verein"));
        }

    }

    @Test
    void bestaetigungsseiteIstImProduktionsprofilOhneAnmeldungErreichbar() throws Exception {
        mockMvc.perform(get("/verifizieren"))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .contains("name=\"email\""));

        mockMvc.perform(post("/verifizieren")
                        .param("email", "kontakt@example.test")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .contains("Falls zu dieser Adresse ein unbestätigtes Konto besteht"));
    }

    @Test
    void hilfeseiteIstOhneAnmeldungInDerProduktionsketteErreichbar() throws Exception {
        mockMvc.perform(get("/so-funktioniert-es"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.view()
                        .name("home/so-funktioniert-es"));

        mockMvc.perform(head("/so-funktioniert-es"))
                .andExpect(status().isOk());

        for (String pfad : List.of(
                "/so-funktioniert-es/", "/so-funktioniert-es/x",
                "/so-funktioniert-es.html", "/hilfe")) {
            mockMvc.perform(get(pfad))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrlPattern("**/login"));
        }
    }

    @Test
    void loginOhneCsrfTokenLeitetZurAnmeldungMitHinweis() throws Exception {
        mockMvc.perform(post("/login")
                        .param("username", "missing-token@example.test")
                        .param("password", "password"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?abgelaufen"));

        assertThat(loginBruteForceSchutz.verbleibendeVersuche("missing-token@example.test")).isEqualTo(5);
        verifyNoInteractions(userDetailsService);
    }

    @Test
    void loginMitFalschemCsrfTokenLeitetUmOhneCredentialsZuPruefen() throws Exception {
        String email = "valid-credentials@example.test";
        doReturn(User.withUsername(email)
                .password(passwordEncoder.encode("password"))
                .authorities("ROLE_USER")
                .build()).when(userDetailsService).loadUserByUsername(email);

        mockMvc.perform(post("/login")
                        .param("username", email)
                        .param("password", "password")
                        .with(csrf().useInvalidToken()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?abgelaufen"));

        assertThat(loginBruteForceSchutz.verbleibendeVersuche(email)).isEqualTo(5);
        verify(userDetailsService, never()).loadUserByUsername(email);
    }

    @Test
    void zweiterFaktorMitFalschemCsrfTokenVerwirftDiePendingAnmeldung() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH,
                org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated(
                        "person@example.test", "n/a", java.util.List.of()));

        mockMvc.perform(post("/login/2fa")
                        .param("code", "123456")
                        .session(session)
                        .with(csrf().useInvalidToken()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?abgelaufen"));

        assertThat(session.isInvalid()).isTrue();
        verifyNoInteractions(twoFaService, loginSession);
    }

    @Test
    void angemeldetePersonMitFalschemLoginCsrfTokenWirdZumDashboardGeleitet() throws Exception {
        mockMvc.perform(post("/login")
                        .with(user("angemeldet"))
                        .with(csrf().useInvalidToken()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void frischesCsrfTokenErlaubtDieAnmeldung() throws Exception {
        String email = "success@example.test";
        aktivesKonto(email);
        when(userDetailsService.loadUserByUsername(email)).thenReturn(User.withUsername(email)
                .password(passwordEncoder.encode("password"))
                .authorities("ROLE_USER")
                .build());

        mockMvc.perform(post("/login")
                        .param("username", email)
                        .param("password", "password")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void produktionsketteHinterlegtDenZweitenSchrittNichtAlsSecurityContext() throws Exception {
        String email = "twofactor@example.test";
        aktivesKonto(email);
        when(userDetailsService.loadUserByUsername(email)).thenReturn(User.withUsername(email)
                .password(passwordEncoder.encode("password"))
                .authorities("ROLE_PLATFORM_ADMIN")
                .build());
        when(twoFaService.findStatus(email)).thenReturn(new TwoFaService.TwoFaStatus(true, null, 0));
        when(twoFaService.istZweiterFaktorAktiv(email)).thenReturn(true);
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post("/login")
                        .session(session)
                        .param("username", email)
                        .param("password", "password")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login/2fa"));

        assertThat(session.getAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH)).isNotNull();
        assertThat(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNull();

        mockMvc.perform(get("/admin").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void falschesPasswortBleibtEinAnmeldefehler() throws Exception {
        String email = "failure@example.test";
        when(userDetailsService.loadUserByUsername(email)).thenReturn(User.withUsername(email)
                .password(passwordEncoder.encode("right-password"))
                .authorities("ROLE_USER")
                .build());

        mockMvc.perform(post("/login")
                        .param("username", email)
                        .param("password", "wrong-password")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));

        assertThat(loginBruteForceSchutz.verbleibendeVersuche(email)).isEqualTo(4);
    }

    @Test
    @DisplayName("AUTH-2FA-S-29: Passwort-Versuche werden reserviert wie Codes")
    void passwortVersucheBeiTechnischerAntwort() throws Exception {
        String email = "technischer-fehler@example.test";
        when(userDetailsService.loadUserByUsername(email)).thenThrow(
                new org.springframework.security.authentication.InternalAuthenticationServiceException("test"));

        mockMvc.perform(post("/login")
                        .param("username", email)
                        .param("password", "password")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());

        assertThat(loginBruteForceSchutz.verbleibendeVersuche(email)).isEqualTo(5);
    }

    @Test
    @DisplayName("AUTH-2FA-S-31: Konten mit unbestätigter Adresse antworten wie alle anderen")
    void unbestaetigteAdresseZaehltFehlversuche() throws Exception {
        String email = "unbestaetigt@example.test";
        when(userDetailsService.loadUserByUsername(email)).thenAnswer(aufruf -> User.withUsername(email)
                .password(passwordEncoder.encode("right-password"))
                .disabled(true)
                .authorities("ROLE_USER")
                .build());

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(anmeldung(email, "192.0.2.31")).andExpect(redirectedUrl("/login?error"));
        }

        mockMvc.perform(anmeldung(email, "192.0.2.31")).andExpect(redirectedUrlPattern("/login?gesperrt=*"));
    }

    @Test
    @DisplayName("AUTH-2FA-S-32: Durch das Rate-Limit abgewiesene Anmeldungen hinterlassen keinen Eintrag")
    void abgewieseneAnmeldungenHinterlassenKeinenEintrag() throws Exception {
        String absender = "192.0.2.32";
        int status = 0;
        for (int i = 0; i < 200 && status != 429; i++) {
            status = mockMvc.perform(anmeldung("limit-" + i + "@example.test", absender))
                    .andReturn().getResponse().getStatus();
        }
        assertThat(status).isEqualTo(429);
        int vorher = loginBruteForceSchutz.anzahlEintraege();

        for (int i = 0; i < 20; i++) {
            mockMvc.perform(anmeldung("abgewiesen-" + i + "@example.test", absender))
                    .andExpect(status().isTooManyRequests());
        }

        assertThat(loginBruteForceSchutz.anzahlEintraege()).isEqualTo(vorher);
    }

    private static MockHttpServletRequestBuilder anmeldung(String email, String absender) {
        return post("/login")
                .header("X-Forwarded-For", absender)
                .param("username", email)
                .param("password", "wrong-password")
                .with(csrf());
    }

    private void aktivesKonto(String email) {
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setAktiv(true);
        when(appUserRepository.findByEmail(email)).thenReturn(Optional.of(user));
    }

    @Test
    @DisplayName("AUTH-2FA-S-26: Abgewiesene Anmeldung bereinigt den Zwischenstand")
    void gesperrtesKontoBleibtVorDerAuthentifizierungGesperrt() throws Exception {
        String email = "locked@example.test";
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH,
                org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated(
                        email, "n/a", java.util.List.of()));
        for (int i = 0; i < 5; i++) {
            loginBruteForceSchutz.fehlversuchRegistrieren(email);
        }

        mockMvc.perform(post("/login")
                        .session(session)
                        .param("username", email)
                        .param("password", "password")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/login?gesperrt=*"));

        assertThat(session.getAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH)).isNull();
        verifyNoInteractions(userDetailsService);
    }

    @Test
    void csrfFehlerAufAnderemFormularBleibt403() throws Exception {
        mockMvc.perform(post("/admin")
                        .with(csrf().useInvalidToken()))
                .andExpect(status().isForbidden());
    }

    @Test
    void beratungIstImProduktionsprofilMitCsrfFuerBesucherErreichbar() throws Exception {
        when(vorteilsseiteService.findeOeffentlicheSeite("abc23456"))
                .thenReturn(Optional.of(new VorteilsseiteView(
                        "Beispielverein", "Versicherungspartnerin", "abc23456", 0, List.of(), List.of(), false)));
        when(vorteilsseiteBeratungService.findeEinwilligungsAnzeige(
                "abc23456", Locale.forLanguageTag("de-CH")))
                .thenReturn(Optional.of(new VorteilsseiteBeratungsAnzeige("Testwortlaut", "aktuelle-kennung")));
        when(vorteilsseiteBeratungService.pruefeDrosselung("abc23456", "127.0.0.1")).thenReturn(true);
        when(vorteilsseiteBeratungService.absenden(
                "abc23456", "Beispiel", "Kontakt", null, "kontakt@example.test", true,
                "aktuelle-kennung", Locale.forLanguageTag("de-CH")))
                .thenReturn(Optional.of(new VorteilsseiteBeratungsLeadErgebnis(UUID.randomUUID(), "test-token")));
        when(vorteilsseiteBasisAdressePort.basisAdresse()).thenReturn("https://public.example");

        mockMvc.perform(post("/v/abc23456/beratung")
                        .param("vorname", "Beispiel")
                        .param("nachname", "Kontakt")
                        .param("email", "kontakt@example.test")
                        .param("einwilligung", "true")
                        .param("einwilligungsKennung", "aktuelle-kennung")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/v/abc23456"));

        verify(vorteilsseiteBeratungService).absenden(
                "abc23456", "Beispiel", "Kontakt", null, "kontakt@example.test", true,
                "aktuelle-kennung", Locale.forLanguageTag("de-CH"));
    }

    @Test
    void beratungBewahrtCsrfSchutzUndNichtFreigegebenePfadeUndMethodenSindGeschuetzt() throws Exception {
        mockMvc.perform(post("/v/abc23456/beratung")
                        .param("vorname", "Beispiel")
                        .param("nachname", "Kontakt")
                        .param("email", "kontakt@example.test")
                        .param("einwilligung", "true")
                        .param("einwilligungsKennung", "aktuelle-kennung"))
                .andExpect(status().isForbidden());
        for (String pfad : List.of(
                "/v/abc23456/andere",
                "/v/abc23456/beratung/y",
                "/v/abc23456/y/beratung",
                "/v/abc23456")) {
            mockMvc.perform(post(pfad).with(csrf()))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrlPattern("**/login"));
        }
        mockMvc.perform(put("/v/abc23456/beratung").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
        mockMvc.perform(delete("/v/abc23456/beratung").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
        verify(vorteilsseiteBeratungService, never()).absenden(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.nullable(String.class),
                org.mockito.ArgumentMatchers.nullable(String.class),
                org.mockito.ArgumentMatchers.anyBoolean(),
                org.mockito.ArgumentMatchers.nullable(String.class),
                org.mockito.ArgumentMatchers.any(Locale.class));
    }

    @Test
    void adminSeiteOhneRechtBleibt403() throws Exception {
        mockMvc.perform(get("/admin").with(user("benutzer")))
                .andExpect(status().isForbidden());
    }

    @Test
    void oidcProduktionsfilterVerwendetDenGemeinsamenZweiFaktorHandlerUndContextSpeicher() {
        OAuth2LoginAuthenticationFilter oidcFilter = securityFilterChain.getFilterChains().stream()
                .flatMap(chain -> chain.getFilters().stream())
                .filter(OAuth2LoginAuthenticationFilter.class::isInstance)
                .map(OAuth2LoginAuthenticationFilter.class::cast)
                .findFirst()
                .orElseThrow();

        assertThat(ReflectionTestUtils.getField(oidcFilter, "successHandler"))
                .isSameAs(loginSuccessHandler);
        assertThat(ReflectionTestUtils.getField(oidcFilter, "securityContextRepository"))
                .isSameAs(securityContextStore);
    }

    @Test
    void oidcOhneLokalemKontoWirdAuchInDerProduktionsketteAbgelehnt() throws Exception {
        Authentication authentication = oidcAuthentication("unbekannt@example.ch");
        MockHttpSession session = new MockHttpSession();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        MockHttpServletResponse response = new MockHttpServletResponse();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);

        securityContextStore.saveContext(context, request, response);
        assertThat(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNull();

        loginSuccessHandler.onAuthenticationSuccess(request, response, authentication);

        assertThat(response.getRedirectedUrl()).isEqualTo("/login?error");
        assertThat(session.isInvalid()).isTrue();
    }

    private Authentication oidcAuthentication(String email) {
        Instant jetzt = Instant.now();
        OidcIdToken token = new OidcIdToken("test-id-token", jetzt, jetzt.plusSeconds(300),
                Map.of("iss", "https://issuer.example", "sub", "test-subject",
                        "aud", List.of("test-client"), "iat", jetzt.getEpochSecond(),
                        "exp", jetzt.plusSeconds(300).getEpochSecond(), "email", email));
        OidcUser providerUser = new DefaultOidcUser(
                List.of(new SimpleGrantedAuthority("ROLE_USER")), token, "sub");
        OidcUser principal = new SponsorplatzOidcUser(providerUser.getAuthorities(), providerUser, email);
        return new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "test");
    }

    @TestConfiguration
    static class OidcClientConfig {

        @Bean
        ClientRegistrationRepository testClientRegistrations() {
            ClientRegistration registration = ClientRegistration.withRegistrationId("test")
                    .clientId("test-client")
                    .clientSecret("test-secret")
                    .authorizationGrantType(
                            org.springframework.security.oauth2.core.AuthorizationGrantType.AUTHORIZATION_CODE)
                    .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                    .scope("openid", "profile", "email")
                    .authorizationUri("http://localhost/oauth2/authorize")
                    .tokenUri("http://localhost/oauth2/token")
                    .userInfoUri("http://localhost/userinfo")
                    .userNameAttributeName("sub")
                    .clientName("Test-Anbieter")
                    .build();
            return new InMemoryClientRegistrationRepository(registration);
        }
    }
}
