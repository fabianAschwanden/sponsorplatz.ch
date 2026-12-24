package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import ch.sponsorplatz.pilotanfrage.domain.PilotPaketEntwurf;
import ch.sponsorplatz.pilotanfrage.domain.PilotPaketEntwurfStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class PilotPaketEntwurfService {

    private final PilotPaketEntwurfAblage ablage;
    private final PilotPaketEntwurfRechtePort rechte;
    private final Clock clock;

    public PilotPaketEntwurfService(
            PilotPaketEntwurfAblage ablage, PilotPaketEntwurfRechtePort rechte, Clock clock) {
        this.ablage = ablage;
        this.rechte = rechte;
        this.clock = clock;
    }

    @Transactional
    public void speichereBeiZusage(
            UUID pilotAnfrageId, UUID organisationId, PilotAnfrage anfrage, Instant zeitpunkt) {
        if (anfrage.rolle() != PilotAnfrageRolle.VEREIN
                || (leer(anfrage.paketname()) && leer(anfrage.gegenleistungen()))) {
            return;
        }
        ablage.speichere(PilotPaketEntwurf.bereit(
                pilotAnfrageId, organisationId, anfrage.paketname(), anfrage.gegenleistungen(), zeitpunkt));
    }

    @Transactional(readOnly = true)
    public List<PilotPaketEntwurfView> findeBereiteFuerOrganisationen(List<UUID> organisationIds, String email) {
        if (organisationIds == null || organisationIds.isEmpty()) {
            return List.of();
        }
        List<UUID> sichtbareOrganisationen = organisationIds.stream()
                .filter(id -> rechte.kannOrganisationSehen(email, id))
                .toList();
        return ablage.findeBereiteFuerOrganisationen(sichtbareOrganisationen).stream()
                .map(this::alsView)
                .toList();
    }

    @Transactional(readOnly = true)
    public PilotPaketEntwurfView findeBereitenFuerBearbeitung(
            UUID organisationId, UUID entwurfId, String email) {
        pruefeBearbeitungsrecht(organisationId, email);
        return findeBereit(organisationId, entwurfId);
    }

    @Transactional
    public void markiereUebernommen(UUID organisationId, UUID entwurfId, String email) {
        pruefeBearbeitungsrecht(organisationId, email);
        PilotPaketEntwurf entwurf = ladeBereit(organisationId, entwurfId);
        ablage.speichere(entwurf.uebernehmen(clock.instant()));
    }

    @Transactional
    public void verwerfe(UUID organisationId, UUID entwurfId, String email) {
        pruefeBearbeitungsrecht(organisationId, email);
        PilotPaketEntwurf entwurf = ladeBereit(organisationId, entwurfId);
        ablage.speichere(entwurf.verwerfen(clock.instant()));
    }

    private PilotPaketEntwurfView findeBereit(UUID organisationId, UUID entwurfId) {
        return alsView(ladeBereit(organisationId, entwurfId));
    }

    private PilotPaketEntwurf ladeBereit(UUID organisationId, UUID entwurfId) {
        return ablage.findeNachIdOrganisationUndStatus(
                        entwurfId, organisationId, PilotPaketEntwurfStatus.BEREIT)
                .orElseThrow(() -> new IllegalArgumentException("Der Paketentwurf wurde nicht gefunden."));
    }

    private void pruefeBearbeitungsrecht(UUID organisationId, String email) {
        if (email == null || !rechte.kannOrganisationBearbeiten(email, organisationId)) {
            throw new PilotPaketEntwurfZugriffVerweigertException();
        }
    }

    private PilotPaketEntwurfView alsView(PilotPaketEntwurf entwurf) {
        return new PilotPaketEntwurfView(
                entwurf.id(), entwurf.organisationId(), entwurf.paketname(), entwurf.gegenleistungen(),
                entwurf.status());
    }

    private static boolean leer(String wert) {
        return wert == null || wert.isBlank();
    }
}
