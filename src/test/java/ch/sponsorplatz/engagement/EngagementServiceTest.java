package ch.sponsorplatz.engagement;

import ch.sponsorplatz.engagement.application.EngagementAbfragen;
import ch.sponsorplatz.engagement.application.EngagementAnsicht;
import ch.sponsorplatz.engagement.domain.EngagementStatus;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.shared.medien.OrganisationLogoLookup;
import ch.sponsorplatz.shared.medien.ProjektCoverLookup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EngagementServiceTest {

    @Mock private EngagementAbfragen engagementAbfragen;
    @Mock private OrganisationRepository orgRepository;
    @Mock private OrganisationLogoLookup logoLookup;
    @Mock private ProjektCoverLookup projektCoverLookup;
    @InjectMocks private EngagementService service;

    @Test
    void startseitenTeaserNutztVeroeffentlichteEngagementsUndFiltertKanton() {
        EngagementAnsicht zentrum = engagement("fc-zuerich", "8001", "Zürich");
        EngagementAnsicht bern = engagement("fc-bern", "3011", "Bern");
        when(engagementAbfragen.findeVeroeffentlichte()).thenReturn(List.of(zentrum, bern));
        when(projektCoverLookup.findeCoverUrls(List.of(zentrum.projektId(), bern.projektId())))
                .thenReturn(Map.of(zentrum.projektId(), "/medien/cover-zh"));

        StartseitenTeaser teaser = service.findeStartseitenEngagements("BE", 6);

        assertThat(teaser.engagements()).extracting(EngagementView::vereinSlug).containsExactly("fc-bern");
        assertThat(teaser.verfuegbareKantone())
                .containsExactly(ch.sponsorplatz.organisation.Kanton.BE, ch.sponsorplatz.organisation.Kanton.ZH);
        assertThat(teaser.vorhanden()).isTrue();
        verify(engagementAbfragen).findeVeroeffentlichte();
    }

    @Test
    void schaufensterLiestNurDieVeroeffentlichtenSponsorEngagements() {
        Organisation sponsor = new Organisation();
        sponsor.setId(UUID.randomUUID());
        sponsor.setName("Beispielmarke");
        sponsor.setSlug("beispielmarke");
        sponsor.setStatus(OrgStatus.ACTIVE);
        EngagementAnsicht engagement = engagement("fc-zuerich", "8001", "Zürich");
        when(orgRepository.findBySlug("beispielmarke")).thenReturn(Optional.of(sponsor));
        when(engagementAbfragen.findeVeroeffentlichteNachSponsor(sponsor.getId()))
                .thenReturn(List.of(engagement));

        SchaufensterAnsicht ansicht = service.findeSchaufenster("beispielmarke", null, Branche.SPORT);

        assertThat(ansicht.anzahlVereine()).isEqualTo(1);
        assertThat(ansicht.nachKanton()).containsKey("ZH");
        verify(engagementAbfragen).findeVeroeffentlichteNachSponsor(sponsor.getId());
    }

    private EngagementAnsicht engagement(String slug, String plz, String ort) {
        UUID projektId = UUID.randomUUID();
        return new EngagementAnsicht(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "Verein " + slug, slug, Branche.SPORT.name(), plz, ort, true,
                UUID.randomUUID(), "Beispielmarke", "beispielmarke", true,
                UUID.randomUUID(), "Paket", projektId, "Anlass", "anlass-" + slug, ort,
                null, null, null, EngagementStatus.ZUGESAGT, true,
                Instant.parse("2026-01-01T00:00:00Z"), List.of());
    }
}
