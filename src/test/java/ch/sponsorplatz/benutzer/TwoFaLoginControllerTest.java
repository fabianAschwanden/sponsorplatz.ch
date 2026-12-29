package ch.sponsorplatz.benutzer;

import ch.sponsorplatz.shared.config.SecurityConfig;
import ch.sponsorplatz.shared.config.LoginBruteForceSchutz;
import ch.sponsorplatz.shared.exception.GlobalExceptionHandler;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.ArrayList;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Controller-Tests für {@link TwoFaLoginController}.
 * Test-IDs AUTH-2FA-10..11 in {@code docs/bestand/specs/AUTH_2FA_TOTP.md}.
 */
@WebMvcTest(controllers = TwoFaLoginController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("dev")
class TwoFaLoginControllerTest {

    private static final String EMAIL = "user@sponsorplatz.ch";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean private TwoFaService twoFaService;
    @MockitoBean private TwoFaLoginSession loginSession;
    @MockitoBean private LoginBruteForceSchutz bruteForceSchutz;
    @MockitoBean private SponsorplatzUserDetailsService userDetailsService;

    private LoginBruteForceSchutz.ZweiterFaktorVersuch versuch;

    @BeforeEach
    void setUp() {
        when(twoFaService.kontoIstAktiv(EMAIL)).thenReturn(true);
        when(bruteForceSchutz.istZweiterFaktorGesperrt(EMAIL)).thenReturn(0L);
        when(bruteForceSchutz.verbleibendeZweiterFaktorVersuche(EMAIL)).thenReturn(5);
        versuch = new LoginBruteForceSchutz().zweitenFaktorVersuchReservieren(EMAIL).orElseThrow();
        when(bruteForceSchutz.zweitenFaktorVersuchReservieren(EMAIL)).thenReturn(Optional.of(versuch));
        when(bruteForceSchutz.zweitenFaktorErfolgAbschliessen(versuch)).thenReturn(true);
    }

    private static Authentication pendingAuth() {
        return new UsernamePasswordAuthenticationToken(
                EMAIL, "n/a", List.of(new SimpleGrantedAuthority("ROLE_USER")));
    }

    @Test
    @DisplayName("AUTH-2FA-10a: GET /login/2fa ohne pending-Auth → Redirect /login")
    void getOhnePendingRedirectsLogin() throws Exception {
        mockMvc.perform(get("/login/2fa"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    @DisplayName("AUTH-2FA-10b: GET /login/2fa mit pending-Auth zeigt Form")
    void getMitPendingZeigtForm() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH, pendingAuth());

        mockMvc.perform(get("/login/2fa").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("benutzer/2fa-login"));
    }

    @Test
    @DisplayName("AUTH-2FA-10c: POST /login/2fa korrekter Code → Auth installiert + Redirect /dashboard")
    void postKorrekterCode() throws Exception {
        MockHttpSession session = new MockHttpSession();
        Authentication auth = pendingAuth();
        session.setAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH, auth);
        when(twoFaService.verifyForLogin(eq(EMAIL), eq("123456"), eq(1)))
                .thenReturn(new TwoFaService.LoginVerifyResult(true, false));

        mockMvc.perform(post("/login/2fa").param("code", "123456").session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));

        verify(loginSession).installAuthentication(eq(auth), any(), any());
        verify(bruteForceSchutz).zweitenFaktorErfolgAbschliessen(versuch);
    }

    @Test
    @DisplayName("AUTH-2FA-10d: POST /login/2fa falscher Code → Redirect /login/2fa?error, Counter +1")
    void postFalscherCode() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH, pendingAuth());
        when(twoFaService.verifyForLogin(eq(EMAIL), eq("000000"), eq(1)))
                .thenReturn(TwoFaService.LoginVerifyResult.MISS);

        mockMvc.perform(post("/login/2fa").param("code", "000000").session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login/2fa?error"));

        // Counter wurde gesetzt
        verify(bruteForceSchutz).zweitenFaktorFehlversuchAbschliessen(versuch);
    }

    @Test
    void pruefungsfehlerGibtReservierungFrei() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH, pendingAuth());
        when(twoFaService.verifyForLogin(eq(EMAIL), eq("123456"), eq(1)))
                .thenThrow(new IllegalStateException("Prüfung fehlgeschlagen"));

        mockMvc.perform(post("/login/2fa").param("code", "123456").session(session).with(csrf()))
                .andExpect(status().isConflict());

        verify(bruteForceSchutz).zweitenFaktorVersuchAbbrechen(versuch);
    }

    @Test
    @DisplayName("AUTH-2FA-11: POST /login/2fa beim 5. Fehlversuch → Lockout-Audit + Session-Invalidate + Redirect")
    void postFuenfterFehlversuchLockout() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH, pendingAuth());
        when(bruteForceSchutz.istZweiterFaktorGesperrt(EMAIL)).thenReturn(10L);
        when(bruteForceSchutz.verbleibendeZweiterFaktorVersuche(EMAIL)).thenReturn(1);
        when(bruteForceSchutz.zweitenFaktorFehlversuchAbschliessen(versuch)).thenReturn(5);
        when(twoFaService.verifyForLogin(eq(EMAIL), eq("000000"), anyInt()))
                .thenReturn(TwoFaService.LoginVerifyResult.MISS);

        mockMvc.perform(post("/login/2fa").param("code", "000000").session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=2fa_locked"));

        verify(twoFaService).protokolliereLockout(EMAIL);
        // Session sollte invalidated sein — neue MockHttpSession-Inspection
        org.assertj.core.api.Assertions.assertThat(session.isInvalid()).isTrue();
    }

    @Test
    @DisplayName("Gesperrter Zweitfaktor lehnt auch einen richtigen Code ab")
    void postGesperrterZweiterFaktorLehntCodeAb() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH, pendingAuth());
        when(bruteForceSchutz.zweitenFaktorVersuchReservieren(EMAIL)).thenReturn(Optional.empty());
        when(bruteForceSchutz.istZweiterFaktorGesperrt(EMAIL)).thenReturn(60L);

        mockMvc.perform(post("/login/2fa").param("code", "123456").session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=2fa_locked"));

        verify(twoFaService, org.mockito.Mockito.never()).verifyForLogin(eq(EMAIL), any(), anyInt());
        org.assertj.core.api.Assertions.assertThat(session.isInvalid()).isTrue();
    }

    @Test
    @DisplayName("Kontosperre verwirft angefangene Anmeldung vor dem zweiten Faktor")
    void postGesperrtesKontoVerwirftAngefangeneAnmeldung() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH, pendingAuth());
        when(twoFaService.kontoIstAktiv(EMAIL)).thenReturn(false);

        mockMvc.perform(post("/login/2fa").param("code", "123456").session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));

        verify(twoFaService, org.mockito.Mockito.never()).verifyForLogin(eq(EMAIL), any(), anyInt());
        org.assertj.core.api.Assertions.assertThat(session.isInvalid()).isTrue();
    }

    @Test
    @DisplayName("Kontostatus wird nach der Sitzungsregistrierung erneut geprüft")
    void nachRegistrierterSitzungWirdKontostatusErneutGeprueft() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH, pendingAuth());
        when(twoFaService.kontoIstAktiv(EMAIL)).thenReturn(true, false);
        when(twoFaService.verifyForLogin(eq(EMAIL), eq("123456"), anyInt()))
                .thenReturn(new TwoFaService.LoginVerifyResult(true, false));
        doAnswer(invocation -> {
            HttpServletRequest request = invocation.getArgument(0);
            request.getSession(false).invalidate();
            return null;
        }).when(loginSession).beendeSitzung(any());

        mockMvc.perform(post("/login/2fa").param("code", "123456").session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));

        verify(loginSession).installAuthentication(any(), any(), any());
        verify(loginSession).beendeSitzung(any());
        org.assertj.core.api.Assertions.assertThat(session.isInvalid()).isTrue();
    }

    @Test
    @DisplayName("AUTH-2FA-S-30: Zweitfaktor-Versuche werden reserviert wie Codes")
    void gleichzeitigeAnfragenPruefenHoechstensFuenfCodes() throws Exception {
        LoginBruteForceSchutz schutz = new LoginBruteForceSchutz();
        TwoFaLoginController controller = new TwoFaLoginController(twoFaService, loginSession, schutz);
        int anzahlAnfragen = 40;
        AtomicInteger gepruefteCodes = new AtomicInteger();
        CountDownLatch fuenfCodesGeprueft = new CountDownLatch(5);
        CountDownLatch pruefungFreigeben = new CountDownLatch(1);
        CountDownLatch start = new CountDownLatch(1);
        when(twoFaService.verifyForLogin(eq(EMAIL), any(), anyInt())).thenAnswer(invocation -> {
            gepruefteCodes.incrementAndGet();
            fuenfCodesGeprueft.countDown();
            if (!pruefungFreigeben.await(10, TimeUnit.SECONDS)) {
                throw new AssertionError("Die kontrollierte Prüfung wurde nicht freigegeben.");
            }
            return TwoFaService.LoginVerifyResult.MISS;
        });

        try (ExecutorService pool = Executors.newFixedThreadPool(anzahlAnfragen)) {
            List<Future<String>> antworten = new ArrayList<>();
            for (int index = 0; index < anzahlAnfragen; index++) {
                antworten.add(pool.submit(() -> {
                    start.await();
                    MockHttpSession session = new MockHttpSession();
                    session.setAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH, pendingAuth());
                    MockHttpServletRequest request = new MockHttpServletRequest();
                    request.setSession(session);
                    return controller.verifizieren(
                            "ungueltig", request, new MockHttpServletResponse(), session);
                }));
            }
            start.countDown();
            org.assertj.core.api.Assertions.assertThat(fuenfCodesGeprueft.await(10, TimeUnit.SECONDS)).isTrue();
            pruefungFreigeben.countDown();
            for (Future<String> antwort : antworten) {
                antwort.get(10, TimeUnit.SECONDS);
            }
        }

        org.assertj.core.api.Assertions.assertThat(gepruefteCodes.get()).isEqualTo(5);
        MockHttpSession sitzung = new MockHttpSession();
        sitzung.setAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH, pendingAuth());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(sitzung);
        String antwort = controller.verifizieren(
                "123456", request, new MockHttpServletResponse(), sitzung);

        org.assertj.core.api.Assertions.assertThat(antwort).isEqualTo("redirect:/login?error=2fa_locked");
        org.assertj.core.api.Assertions.assertThat(gepruefteCodes.get()).isEqualTo(5);
    }
}
