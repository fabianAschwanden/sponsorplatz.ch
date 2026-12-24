package ch.sponsorplatz.pilotanfrage.adapter.in.projekt;

import ch.sponsorplatz.pilotanfrage.application.PilotPaketEntwurfService;
import ch.sponsorplatz.pilotanfrage.application.PilotPaketEntwurfView;
import ch.sponsorplatz.pilotanfrage.application.PilotPaketEntwurfZugriffVerweigertException;
import ch.sponsorplatz.projekt.PaketEntwurfPort;
import ch.sponsorplatz.projekt.PaketEntwurfView;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class PilotPaketEntwurfProjektAdapter implements PaketEntwurfPort {

    private final PilotPaketEntwurfService entwurfService;

    public PilotPaketEntwurfProjektAdapter(PilotPaketEntwurfService entwurfService) {
        this.entwurfService = entwurfService;
    }

    @Override
    public List<PaketEntwurfView> findeBereiteFuerOrganisationen(List<UUID> organisationIds, String email) {
        return entwurfService.findeBereiteFuerOrganisationen(organisationIds, email).stream()
                .map(PilotPaketEntwurfProjektAdapter::alsView)
                .toList();
    }

    @Override
    public PaketEntwurfView findeBereitenFuerBearbeitung(UUID organisationId, UUID entwurfId, String email) {
        try {
            return alsView(entwurfService.findeBereitenFuerBearbeitung(organisationId, entwurfId, email));
        } catch (PilotPaketEntwurfZugriffVerweigertException e) {
            throw new ch.sponsorplatz.projekt.PaketEntwurfZugriffVerweigertException();
        }
    }

    @Override
    public void markiereUebernommen(UUID organisationId, UUID entwurfId, String email) {
        try {
            entwurfService.markiereUebernommen(organisationId, entwurfId, email);
        } catch (PilotPaketEntwurfZugriffVerweigertException e) {
            throw new ch.sponsorplatz.projekt.PaketEntwurfZugriffVerweigertException();
        }
    }

    @Override
    public void verwerfe(UUID organisationId, UUID entwurfId, String email) {
        try {
            entwurfService.verwerfe(organisationId, entwurfId, email);
        } catch (PilotPaketEntwurfZugriffVerweigertException e) {
            throw new ch.sponsorplatz.projekt.PaketEntwurfZugriffVerweigertException();
        }
    }

    private static PaketEntwurfView alsView(PilotPaketEntwurfView entwurf) {
        return new PaketEntwurfView(entwurf.id(), entwurf.paketname(), entwurf.gegenleistungen());
    }
}
