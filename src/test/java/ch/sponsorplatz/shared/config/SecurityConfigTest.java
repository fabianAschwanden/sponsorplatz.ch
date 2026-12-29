package ch.sponsorplatz.shared.config;

import ch.sponsorplatz.benutzer.LoginController;
import ch.sponsorplatz.organisation.OrganisationController;
import ch.sponsorplatz.benutzer.RegistrierungController;
import ch.sponsorplatz.admin.AdminDashboardController;
import ch.sponsorplatz.admin.AdminService;
import ch.sponsorplatz.organisation.AccessControl;
import ch.sponsorplatz.benutzer.AppUserService;
import ch.sponsorplatz.organisation.OrganisationService;
import ch.sponsorplatz.region.application.StufenPruefung;
import ch.sponsorplatz.benutzer.SponsorplatzUserDetailsService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteView;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteZugriffVerweigertException;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBasisAdressePort;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeitragService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseitePartnerbetriebService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteReichweiteService;
import ch.sponsorplatz.vorteilsseite.adapter.in.web.VorteilsseiteController;
import ch.sponsorplatz.vorteilsseite.adapter.in.web.VorteilsseiteOeffentlichController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests für Security-Konfiguration (SEC-01..06).
 */
@WebMvcTest(controllers = {RegistrierungController.class, LoginController.class, OrganisationController.class,
        AdminDashboardController.class, VorteilsseiteController.class, VorteilsseiteOeffentlichController.class})
@Import(SecurityConfig.class)
@ActiveProfiles("dev")
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AppUserService appUserService;

    @MockitoBean
    private AdminService adminService;

    @Autowired
    private LoginBruteForceSchutz loginBruteForceSchutz;

    @MockitoBean
    private SponsorplatzUserDetailsService userDetailsService;

    @MockitoBean
    private OrganisationService organisationService;

    @MockitoBean
    private AccessControl accessControl;

    @MockitoBean
    private ch.sponsorplatz.organisation.OrgHierarchieService hierarchieService;

    @MockitoBean
    private ch.sponsorplatz.organisation.MitgliedschaftService mitgliedschaftService;

    @MockitoBean
    private ch.sponsorplatz.shared.medien.OrganisationLogoLookup logoLookup;

    @MockitoBean
    private StufenPruefung stufenPruefung;

    @MockitoBean
    private ch.sponsorplatz.organisation.OrganisationsLoeschauftragService loeschauftragService;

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

    /** SEC-01: GET /login → 200. */
    @Test
    void loginSeiteErreichbar() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk());
    }

    /** SEC-02: GET /organisationen ohne Login → Redirect zu /login (nur Home + /kontakt + Auth-Flows sind public). */
    @Test
    void organisationenListeErfordertLogin() throws Exception {
        mockMvc.perform(get("/organisationen"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void oeffentlicheVereinsprofileErfordernKeineAnmeldung() throws Exception {
        mockMvc.perform(get("/vereine/beispielverein"))
                .andExpect(status().isNotFound());
    }

    @Test
    void beispielVorteilsseiteIstNurUnterDenBeidenOeffentlichenAdressenErreichbar() throws Exception {
        for (String pfad : new String[]{"/kunde", "/kunde/"}) {
            String html = mockMvc.perform(get(pfad))
                    .andExpect(status().isOk())
                    .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"))
                    .andReturn().getResponse().getContentAsString();
            assertThat(html).contains("Beispiel", "name=\"robots\" content=\"noindex, nofollow\"",
                    "/css/vorteilsseite.css", "/js/vorteilsseite.js")
                    .doesNotContain("https://", "http://", "href=\"/so-funktioniert-es\"");
        }

        mockMvc.perform(get("/kunde/privat"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void kundeVerwendetDieDatenbankseiteWennDieBeispielseiteVorhandenIst() throws Exception {
        when(vorteilsseiteService.findeOeffentlicheBeispielseite())
                .thenReturn(Optional.of(new VorteilsseiteView(
                        "Turnverein Musterdorf", "Versicherungspartnerin", "muster22", 0,
                        List.of(), List.of(), false, true)));

        String html = mockMvc.perform(get("/kunde/"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"))
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("Turnverein Musterdorf", "/css/vorteilsseite-datenbank.css", "Beispiel")
                .doesNotContain("/css/vorteilsseite.css");
    }

    @Test
    void freigegebeneVorteilsseiteIstOeffentlichUndNoindex() throws Exception {
        when(vorteilsseiteService.findeOeffentlicheSeite("abc23456"))
                .thenReturn(Optional.of(new VorteilsseiteView(
                        "Beispielverein", "Versicherungspartnerin", "abc23456", 0,
                        List.of(), List.of(), false)));

        String html = mockMvc.perform(get("/v/abc23456"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"))
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("Beispielverein", "Versicherungspartnerin",
                "name=\"robots\" content=\"noindex, nofollow\"", "/v/abc23456");
    }

    @Test
    void unbekannterKurzlinkLiefert404OhneLogin() throws Exception {
        when(vorteilsseiteService.findeOeffentlicheSeite("unbekannt")).thenReturn(Optional.empty());

        mockMvc.perform(get("/v/unbekannt"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deaktivierteBeratungIstNichtSichtbarUndDerPostLiefert404() throws Exception {
        when(vorteilsseiteService.findeOeffentlicheSeite("abc23456"))
                .thenReturn(Optional.of(new VorteilsseiteView(
                        "Beispielverein", "Versicherungspartnerin", "abc23456", 0,
                        List.of(), List.of(), false)));

        String html = mockMvc.perform(get("/v/abc23456"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).doesNotContain("id=\"beratung\"");

        mockMvc.perform(post("/v/abc23456/beratung")
                        .with(csrf())
                        .param("vorname", "Beispiel")
                        .param("nachname", "Mitglied")
                        .param("telefon", "0791234567")
                        .param("einwilligung", "true"))
                .andExpect(status().isNotFound());
    }

    @Test
    void vorschauBleibtHinterDerAnmeldung() throws Exception {
        mockMvc.perform(get("/organisationen/verein-muster/vorteilsseite/abc23456/vorschau"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @WithMockUser
    void vorschauIstAngemeldetErreichbarUndNoindex() throws Exception {
        when(vorteilsseiteService.findeVorschau("verein-muster", "abc23456"))
                .thenReturn(Optional.of(new VorteilsseiteView(
                        "Beispielverein", "Versicherungspartnerin", "abc23456", 0,
                        List.of(), List.of(), true)));

        mockMvc.perform(get("/organisationen/verein-muster/vorteilsseite/abc23456/vorschau"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"))
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .contains("Vorschau, noch nicht öffentlich"));
    }

    @Test
    @WithMockUser
    void vorschauVerweigertFehlendesBearbeitungsrecht() throws Exception {
        when(vorteilsseiteService.findeVorschau("verein-muster", "abc23456"))
                .thenThrow(new VorteilsseiteZugriffVerweigertException());

        mockMvc.perform(get("/organisationen/verein-muster/vorteilsseite/abc23456/vorschau"))
                .andExpect(status().isForbidden());
    }

    /** SEC-03: GET /organisationen/{slug}/bearbeiten ohne Login → Redirect zu /login. */
    @Test
    void bearbeitenOhneLoginRedirectZuLogin() throws Exception {
        mockMvc.perform(get("/organisationen/test-org/bearbeiten"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    /** SEC-04: POST /logout → Redirect. */
    @Test
    @WithMockUser
    void logoutRedirected() throws Exception {
        mockMvc.perform(post("/logout").with(csrf()))
                .andExpect(status().is3xxRedirection());
    }

    /** SEC-05: Login mit gültigen Credentials → Redirect. */
    @Test
    void loginMitGueltigemUser() throws Exception {
        mockMvc.perform(post("/login")
                        .param("username", "test@example.com")
                        .param("password", "passwort123")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());
    }

    /** SEC-06: Login mit falschen Credentials → zurück zu /login?error. */
    @Test
    void loginMitFalschenCredentials() throws Exception {
        mockMvc.perform(post("/login")
                        .param("username", "falsch@example.com")
                        .param("password", "falsch")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void loginOhneCsrfTokenLeitetZurAnmeldungMitHinweis() throws Exception {
        mockMvc.perform(post("/login")
                        .param("username", "test@example.com")
                        .param("password", "passwort123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?abgelaufen"));
    }

    @Test
    void loginMitUngueltigemCsrfTokenLeitetZurAnmeldungUndZaehltNichtAlsFehlversuch() throws Exception {
        int verbleibendVorher = loginBruteForceSchutz.verbleibendeVersuche("test@example.com");

        mockMvc.perform(post("/login")
                        .param("username", "test@example.com")
                        .param("password", "passwort123")
                        .with(csrf().useInvalidToken()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?abgelaufen"));

        assertThat(loginBruteForceSchutz.verbleibendeVersuche("test@example.com"))
                .isEqualTo(verbleibendVorher);
    }

    @Test
    void angemeldetePersonMitUngueltigemLoginCsrfTokenWirdZumDashboardGeleitet() throws Exception {
        mockMvc.perform(post("/login")
                        .with(csrf().useInvalidToken())
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("benutzer")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void loginHinweisWirdInAllenVierSprachenAlsStatusGerendert() throws Exception {
        for (var sprachMeldung : List.<String[]>of(
                new String[]{"de-CH", "Die Seite war abgelaufen, bitte nochmals anmelden."},
                new String[]{"en", "The page expired. Please sign in again."},
                new String[]{"fr-CH", "La page a expiré. Veuillez vous reconnecter."},
                new String[]{"it-CH", "La pagina è scaduta. Accedi di nuovo."})) {
            String html = mockMvc.perform(get("/login")
                            .param("abgelaufen", "")
                            .param("lang", sprachMeldung[0].substring(0, 2)))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();

            assertThat(html).contains("class=\"app-meldung info login-abgelaufen\" role=\"status\"",
                    sprachMeldung[1]);
        }
    }

    @Test
    void csrfFehlerAufAnderemFormularBleibt403() throws Exception {
        mockMvc.perform(post("/v/abc23456/beratung")
                        .with(csrf().useInvalidToken()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser
    void adminSeiteOhneRechtBleibt403() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().isForbidden());
    }
}

