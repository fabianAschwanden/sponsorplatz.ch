package ch.sponsorplatz.projekt;

import ch.sponsorplatz.benutzer.SponsorplatzUserDetailsService;
import ch.sponsorplatz.shared.config.SecurityConfig;
import ch.sponsorplatz.shared.exception.NotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(controllers = PaketsucheController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("dev")
class PaketsucheControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PaketsucheService paketsuche;

    @MockitoBean
    private SponsorplatzUserDetailsService userDetailsService;

    @Test
    @WithMockUser(username = "sponsor@example.test")
    void getFormularLeitetFilterAnServiceWeiterUndIstOhneJavaScriptNutzbar() throws Exception {
        when(paketsuche.suche("sponsor@example.test", "Volleyballclub in Baden", "pilot",
                ch.sponsorplatz.organisation.VereinsSportart.BALLSPORT, true, 2))
                .thenReturn(new PaketsucheSeite(
                        java.util.List.of(), java.util.List.of(),
                        java.util.List.of(new PaketsucheFilterChip(
                                ch.sponsorplatz.organisation.VereinsSportart.BALLSPORT, null, "in Baden")),
                        "Volleyballclub in Baden", "pilot",
                        ch.sponsorplatz.organisation.VereinsSportart.BALLSPORT, true, 2, 0, 0));

        mockMvc.perform(MockMvcRequestBuilders.get("/paketsuche")
                        .param("q", "Volleyballclub in Baden")
                        .param("region", "pilot")
                        .param("sportart", "BALLSPORT")
                        .param("aktivierbar", "true", "false")
                        .param("seite", "2"))
                .andExpect(status().isOk())
                .andExpect(view().name("projekt/paketsuche"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.containsString("q=in%20Baden")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.containsString("sportart=&amp;")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.not(
                                org.hamcrest.Matchers.containsString("sportart=BALLSPORT"))));

        verify(paketsuche).suche("sponsor@example.test", "Volleyballclub in Baden", "pilot",
                ch.sponsorplatz.organisation.VereinsSportart.BALLSPORT, true, 2);
    }

    @Test
    @WithMockUser(username = "sponsor@example.test")
    void aktivierbarkeitIstStandardmaessigEingeschaltetUndKannAbgeschaltetWerden() throws Exception {
        when(paketsuche.suche("sponsor@example.test", null, null, null, true, 0))
                .thenReturn(new PaketsucheSeite(
                        java.util.List.of(), java.util.List.of(), java.util.List.of(),
                        null, null, null, true, 0, 0, 0));
        when(paketsuche.suche("sponsor@example.test", null, null, null, false, 0))
                .thenReturn(new PaketsucheSeite(
                        java.util.List.of(), java.util.List.of(), java.util.List.of(),
                        null, null, null, false, 0, 0, 0));

        mockMvc.perform(MockMvcRequestBuilders.get("/paketsuche"))
                .andExpect(status().isOk());
        mockMvc.perform(MockMvcRequestBuilders.get("/paketsuche").param("aktivierbar", "false"))
                .andExpect(status().isOk());

        verify(paketsuche).suche("sponsor@example.test", null, null, null, true, 0);
        verify(paketsuche).suche("sponsor@example.test", null, null, null, false, 0);
    }

    @Test
    @WithAnonymousUser
    void anonymWeiterleitungZurAnmeldung() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get("/paketsuche"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(username = "ungepruefter-sponsor@example.test")
    void nichtGepruefterSponsorErhaelt403() throws Exception {
        when(paketsuche.suche("ungepruefter-sponsor@example.test", null, null, null, true, 0))
                .thenThrow(new AccessDeniedException("Nicht erlaubt."));

        mockMvc.perform(MockMvcRequestBuilders.get("/paketsuche"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "sponsor@example.test")
    void nichtFreigeschalteteRegionErhaelt404() throws Exception {
        when(paketsuche.suche("sponsor@example.test", null, "nicht-freigeschaltet", null, true, 0))
                .thenThrow(new NotFoundException("Die Region ist für die Suche nicht freigeschaltet."));

        mockMvc.perform(MockMvcRequestBuilders.get("/paketsuche").param("region", "nicht-freigeschaltet"))
                .andExpect(status().isNotFound());
    }
}
