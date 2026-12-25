package ch.sponsorplatz.engagement;

import ch.sponsorplatz.engagement.adapter.in.web.EngagementOrganisationsController;
import ch.sponsorplatz.engagement.application.EngagementAbfragen;
import ch.sponsorplatz.engagement.application.EngagementAnsicht;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungService;
import ch.sponsorplatz.engagement.application.EngagementSchaufensterDienst;
import ch.sponsorplatz.engagement.domain.EngagementStatus;
import ch.sponsorplatz.organisation.AccessControl;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationService;
import ch.sponsorplatz.organisation.OrganisationView;
import ch.sponsorplatz.shared.config.SecurityConfig;
import ch.sponsorplatz.shared.exception.GlobalExceptionHandler;
import ch.sponsorplatz.benutzer.SponsorplatzUserDetailsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(controllers = EngagementOrganisationsController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("dev")
class EngagementOrganisationsControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private EngagementAbfragen engagementAbfragen;
    @MockitoBean private EngagementBeteiligungService beteiligungen;
    @MockitoBean private EngagementSchaufensterDienst schaufenster;
    @MockitoBean private OrganisationService organisationService;
    @MockitoBean private AccessControl accessControl;
    @MockitoBean private SponsorplatzUserDetailsService userDetailsService;

    @Test
    @WithMockUser
    void vereinsmitgliedSiehtListeUndDetail() throws Exception {
        UUID vereinId = UUID.randomUUID();
        UUID engagementId = UUID.randomUUID();
        when(organisationService.findeViewNachSlug("verein")).thenReturn(Optional.of(org(vereinId, "verein")));
        when(accessControl.kannSponsorDatenSehen(eq(vereinId), any())).thenReturn(true);
        when(engagementAbfragen.findeNachOrganisation(vereinId)).thenReturn(List.of(engagement(vereinId, UUID.randomUUID())));
        when(engagementAbfragen.findeNachId(engagementId))
                .thenReturn(Optional.of(engagement(vereinId, UUID.randomUUID(), engagementId)));
        when(beteiligungen.findeAnsichten(engagementId, vereinId, false)).thenReturn(List.of());

        mockMvc.perform(get("/organisationen/verein/engagements"))
                .andExpect(status().isOk())
                .andExpect(view().name("engagement/organisations-liste"));
        mockMvc.perform(get("/organisationen/verein/engagements/" + engagementId))
                .andExpect(status().isOk())
                .andExpect(view().name("engagement/organisations-detail"));
    }

    @Test
    @WithMockUser
    void sponsorMitgliedSiehtDetail() throws Exception {
        UUID vereinId = UUID.randomUUID();
        UUID sponsorId = UUID.randomUUID();
        UUID engagementId = UUID.randomUUID();
        when(organisationService.findeViewNachSlug("sponsor")).thenReturn(Optional.of(org(sponsorId, "sponsor")));
        when(accessControl.kannSponsorDatenSehen(eq(sponsorId), any())).thenReturn(true);
        when(engagementAbfragen.findeNachId(engagementId))
                .thenReturn(Optional.of(engagement(vereinId, sponsorId, engagementId)));
        when(beteiligungen.findeAnsichten(engagementId, sponsorId, false)).thenReturn(List.of());

        mockMvc.perform(get("/organisationen/sponsor/engagements/" + engagementId))
                .andExpect(status().isOk())
                .andExpect(view().name("engagement/organisations-detail"));
    }

    @Test
    @WithMockUser
    void andereOrganisationSiehtNurNotFound() throws Exception {
        UUID orgId = UUID.randomUUID();
        when(organisationService.findeViewNachSlug("andere")).thenReturn(Optional.of(org(orgId, "andere")));
        when(accessControl.kannSponsorDatenSehen(eq(orgId), any())).thenReturn(false);

        mockMvc.perform(get("/organisationen/andere/engagements"))
                .andExpect(status().isNotFound());
    }

    @Test
    void anonymePersonSiehtNurNotFound() throws Exception {
        UUID orgId = UUID.randomUUID();
        when(organisationService.findeViewNachSlug("verein")).thenReturn(Optional.of(org(orgId, "verein")));
        when(accessControl.kannSponsorDatenSehen(eq(orgId), any())).thenReturn(false);

        mockMvc.perform(get("/organisationen/verein/engagements"))
                .andExpect(status().isNotFound());
    }

    private OrganisationView org(UUID id, String slug) {
        Organisation org = new Organisation();
        org.setId(id);
        org.setName(slug);
        org.setSlug(slug);
        org.setTyp(OrgTyp.VEREIN);
        org.setStatus(OrgStatus.ACTIVE);
        return OrganisationView.von(org);
    }

    private EngagementAnsicht engagement(UUID vereinId, UUID sponsorId) {
        return engagement(vereinId, sponsorId, UUID.randomUUID());
    }

    private EngagementAnsicht engagement(UUID vereinId, UUID sponsorId, UUID engagementId) {
        return new EngagementAnsicht(
                engagementId, UUID.randomUUID(), vereinId, "Verein", "verein", "SPORT", "8001", "Zürich", false,
                sponsorId, "Sponsor", "sponsor", false, UUID.randomUUID(), "Paket", UUID.randomUUID(),
                "Projekt", "projekt", "Zürich", null, null, null, EngagementStatus.ZUGESAGT, false,
                Instant.parse("2026-01-01T00:00:00Z"), List.of());
    }
}
