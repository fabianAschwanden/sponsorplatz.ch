package ch.sponsorplatz.admin;

import ch.sponsorplatz.benutzer.SponsorplatzUserDetailsService;
import ch.sponsorplatz.organisation.OrganisationsLoeschauftragService;
import ch.sponsorplatz.organisation.OrganisationsLoeschauftragBereitsBearbeitetException;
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
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AdminOrganisationsLoeschungController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("dev")
class AdminOrganisationsLoeschungControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrganisationsLoeschauftragService loeschauftragService;

    @MockitoBean
    private SponsorplatzUserDetailsService userDetailsService;

    @Test
    @WithMockUser(roles = "PLATFORM_ADMIN")
    void bereitsBearbeiteterAuftragLeitetMitHinweisZurueck() throws Exception {
        UUID auftragId = UUID.randomUUID();
        doThrow(new OrganisationsLoeschauftragBereitsBearbeitetException())
                .when(loeschauftragService).fuehreAus(auftragId);

        mockMvc.perform(post("/admin/organisations-loeschungen/" + auftragId + "/ausfuehren").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/organisations-loeschungen"))
                .andExpect(flash().attribute(
                        "fehlermeldungKey", "admin.orgLoeschung.bereitsBearbeitet"));
    }
}
