package ch.sponsorplatz.pilotanfrage.adapter.in.web;

import ch.sponsorplatz.benutzer.AppUserService;
import ch.sponsorplatz.benutzer.SponsorplatzUserDetailsService;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageVerwaltungService;
import ch.sponsorplatz.shared.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(controllers = AdminPilotAnfrageController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("dev")
class AdminPilotAnfrageControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private SponsorplatzUserDetailsService userDetailsService;
    @MockitoBean private AppUserService appUserService;
    @MockitoBean private PilotAnfrageVerwaltungService verwaltung;

    @Test
    @WithMockUser(username = "user@example.test")
    void listeIstFuerNichtAdminsGesperrt() throws Exception {
        mockMvc.perform(get("/admin/pilot-anfragen"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin@example.test", roles = "PLATFORM_ADMIN")
    void listeIstFuerPlattformAdminsErreichbar() throws Exception {
        UUID adminId = UUID.randomUUID();
        when(appUserService.findeOptionalIdNachEmail("admin@example.test")).thenReturn(Optional.of(adminId));
        when(verwaltung.findeAlle(adminId, null)).thenReturn(List.of());

        mockMvc.perform(get("/admin/pilot-anfragen"))
                .andExpect(status().isOk())
                .andExpect(view().name("pilotanfrage/admin-liste"));
    }
}
