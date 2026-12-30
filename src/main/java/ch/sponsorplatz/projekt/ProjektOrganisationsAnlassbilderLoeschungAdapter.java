package ch.sponsorplatz.projekt;

import ch.sponsorplatz.organisation.OrganisationAnlassbilderLoeschungPort;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class ProjektOrganisationsAnlassbilderLoeschungAdapter implements OrganisationAnlassbilderLoeschungPort {

    private final EventService eventService;

    public ProjektOrganisationsAnlassbilderLoeschungAdapter(EventService eventService) {
        this.eventService = eventService;
    }

    @Override
    public void loescheAnlassbilder(UUID organisationId) {
        eventService.loescheBilderNachOrg(organisationId);
    }
}
