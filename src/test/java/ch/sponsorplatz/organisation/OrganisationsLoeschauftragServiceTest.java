package ch.sponsorplatz.organisation;

import ch.sponsorplatz.shared.exception.NotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrganisationsLoeschauftragServiceTest {

    @Mock private OrganisationsLoeschauftragRepository auftraege;
    @Mock private OrganisationRepository organisationen;
    @Mock private MitgliedschaftRepository mitgliedschaften;
    @Mock private OrganisationEngagementPort engagements;
    @Mock private OrganisationAnlassbilderLoeschungPort anlassbilder;
    @Mock private OrganisationLoeschungProtokollPort protokollPort;
    @Mock private JdbcTemplate jdbc;

    @Test
    void organisationsLoeschauftragEntferntAuchAnlassbilder() {
        UUID auftragId = UUID.randomUUID();
        UUID organisationId = UUID.randomUUID();
        OrganisationsLoeschauftrag auftrag = new OrganisationsLoeschauftrag(organisationId, Instant.now());
        Organisation organisation = new Organisation();
        organisation.setId(organisationId);
        organisation.setName("Beispielverein");
        when(auftraege.findeNachIdFuerUpdate(auftragId)).thenReturn(Optional.of(auftrag));
        when(organisationen.findeNachIdFuerUpdate(organisationId)).thenReturn(Optional.of(organisation));
        when(mitgliedschaften.findByOrgId(organisationId)).thenReturn(List.of());
        doReturn(List.of()).when(jdbc).query(
                anyString(), org.mockito.ArgumentMatchers.<RowMapper<UUID>>any(), any(Object[].class));

        OrganisationsLoeschauftragService service = new OrganisationsLoeschauftragService(
                auftraege, organisationen, mitgliedschaften, engagements, anlassbilder,
                protokollPort, jdbc, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));

        service.fuehreAus(auftragId);

        verify(anlassbilder).loescheAnlassbilder(organisationId);
    }
}
