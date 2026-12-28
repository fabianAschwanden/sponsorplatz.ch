package ch.sponsorplatz.shared.config;

import ch.sponsorplatz.admin.AdminDashboardController;
import ch.sponsorplatz.admin.AdminService;
import ch.sponsorplatz.benutzer.LoginController;
import ch.sponsorplatz.benutzer.SponsorplatzUserDetailsService;
import ch.sponsorplatz.benutzer.TwoFaAuthenticationSuccessHandler;
import ch.sponsorplatz.benutzer.TwoFaLoginController;
import ch.sponsorplatz.benutzer.TwoFaLoginSession;
import ch.sponsorplatz.benutzer.TwoFaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {LoginController.class, TwoFaLoginController.class, AdminDashboardController.class})
@Import(SecurityConfig.class)
@ActiveProfiles("prod")
class SecurityConfigProdTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private LoginBruteForceSchutz loginBruteForceSchutz;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private SponsorplatzUserDetailsService userDetailsService;

    @MockitoBean
    private TwoFaService twoFaService;

    @MockitoBean
    private TwoFaLoginSession loginSession;

    @MockitoBean
    private AdminService adminService;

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
    void gesperrtesKontoBleibtVorDerAuthentifizierungGesperrt() throws Exception {
        String email = "locked@example.test";
        for (int i = 0; i < 5; i++) {
            loginBruteForceSchutz.fehlversuchRegistrieren(email);
        }

        mockMvc.perform(post("/login")
                        .param("username", email)
                        .param("password", "password")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/login?gesperrt=*"));

        verifyNoInteractions(userDetailsService);
    }

    @Test
    void csrfFehlerAufAnderemFormularBleibt403() throws Exception {
        mockMvc.perform(post("/admin")
                        .with(csrf().useInvalidToken()))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminSeiteOhneRechtBleibt403() throws Exception {
        mockMvc.perform(get("/admin").with(user("benutzer")))
                .andExpect(status().isForbidden());
    }
}
