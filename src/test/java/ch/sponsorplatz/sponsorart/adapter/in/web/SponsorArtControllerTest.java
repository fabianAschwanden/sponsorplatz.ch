package ch.sponsorplatz.sponsorart.adapter.in.web;

import ch.sponsorplatz.benutzer.AppUserService;
import ch.sponsorplatz.benutzer.SponsorplatzUserDetailsService;
import ch.sponsorplatz.shared.config.SecurityConfig;
import ch.sponsorplatz.sponsorart.application.SponsorArtAnwendung;
import ch.sponsorplatz.sponsorart.application.SponsorArtZugriffVerweigertException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = SponsorArtController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("dev")
class SponsorArtControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private SponsorplatzUserDetailsService userDetailsService;
    @MockitoBean private AppUserService appUserService;
    @MockitoBean private SponsorArtAnwendung anwendung;

    @Test
    @WithMockUser(username = "mitglied@example.test")
    void programmverwaltungIstFuerNichtmitgliederGesperrt() throws Exception {
        UUID benutzerId = UUID.randomUUID();
        when(appUserService.findeOptionalIdNachEmail("mitglied@example.test"))
                .thenReturn(Optional.of(benutzerId));
        when(anwendung.programme("beispielmarke", benutzerId))
                .thenThrow(new SponsorArtZugriffVerweigertException());

        mockMvc.perform(get("/marken/beispielmarke/programme"))
                .andExpect(status().isForbidden());
    }
}
