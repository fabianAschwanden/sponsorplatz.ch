package ch.sponsorplatz.organisation;

import ch.sponsorplatz.benutzer.AppUserService;
import ch.sponsorplatz.benutzer.SponsorplatzUserDetailsService;
import ch.sponsorplatz.shared.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = OrganisationsLoeschauftragController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("dev")
class OrganisationsLoeschauftragControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrganisationsLoeschauftragService loeschauftragService;

    @MockitoBean
    private AppUserService appUserService;

    @MockitoBean
    private SponsorplatzUserDetailsService userDetailsService;

    @Test
    @WithMockUser(username = "owner@example.test")
    void doppelterOffenerAuftragLeitetMitHinweisZurueck() throws Exception {
        UUID userId = UUID.randomUUID();
        when(appUserService.findeIdNachEmail("owner@example.test")).thenReturn(userId);
        doThrow(new OrganisationsLoeschauftragBereitsOffenException())
                .when(loeschauftragService).fordereAn("beispiel", userId);

        mockMvc.perform(post("/organisationen/beispiel/loeschauftrag")
                        .param("bestaetigung", "true")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/organisationen/beispiel/loeschauftrag"))
                .andExpect(flash().attribute("fehlermeldungKey", "orgLoeschung.bereitsOffen"));
    }

    @Test
    @WithMockUser(username = "owner@example.test")
    void fehlendeBestaetigungLeitetMitHinweisZurueck() throws Exception {
        mockMvc.perform(post("/organisationen/beispiel/loeschauftrag").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/organisationen/beispiel/loeschauftrag"))
                .andExpect(flash().attribute(
                        "fehlermeldungKey", "orgLoeschung.bestaetigungErforderlich"));
    }
}
