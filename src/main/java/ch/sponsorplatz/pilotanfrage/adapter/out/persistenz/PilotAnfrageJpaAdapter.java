package ch.sponsorplatz.pilotanfrage.adapter.out.persistenz;

import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageAblage;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageAufbewahrungAblage;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageVerwaltungAblage;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageVerwaltungView;
import ch.sponsorplatz.pilotanfrage.domain.Einwilligung;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageStatus;
import ch.sponsorplatz.organisation.OrganisationRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;

@Repository
public class PilotAnfrageJpaAdapter
        implements PilotAnfrageAblage, PilotAnfrageVerwaltungAblage, PilotAnfrageAufbewahrungAblage {

    private final PilotAnfrageRepository anfragen;
    private final EinwilligungRepository einwilligungen;
    private final OrganisationRepository organisationen;
    private final PilotPaketEntwurfRepository paketEntwuerfe;
    private final PilotEinladungRepository pilotEinladungen;

    public PilotAnfrageJpaAdapter(PilotAnfrageRepository anfragen, EinwilligungRepository einwilligungen,
            OrganisationRepository organisationen, PilotPaketEntwurfRepository paketEntwuerfe,
            PilotEinladungRepository pilotEinladungen) {
        this.anfragen = anfragen;
        this.einwilligungen = einwilligungen;
        this.organisationen = organisationen;
        this.paketEntwuerfe = paketEntwuerfe;
        this.pilotEinladungen = pilotEinladungen;
    }

    @Override
    @Transactional
    public UUID speichereOderAktualisiere(PilotAnfrage anfrage, Einwilligung einwilligung, Instant jetzt) {
        return speichereOderAktualisiere(anfrage, einwilligung, jetzt, PilotAnfrageStatus.NEU);
    }

    @Override
    @Transactional
    public UUID speichereOderAktualisiere(
            PilotAnfrage anfrage, Einwilligung einwilligung, Instant jetzt, PilotAnfrageStatus startStatus) {
        return speichereOderAktualisiere(anfrage, einwilligung, jetzt, startStatus, null);
    }

    @Override
    @Transactional
    public UUID speichereOderAktualisiere(
            PilotAnfrage anfrage, Einwilligung einwilligung, Instant jetzt,
            PilotAnfrageStatus startStatus, UUID eingeladenVonSponsorId) {
        Optional<PilotAnfrageEntity> bestehende = anfragen
                .findFirstByEmailIgnoreCaseAndOrganisationsNameIgnoreCaseAndRolleAndAktualisiertAmAfterOrderByAktualisiertAmDesc(
                        anfrage.email(), anfrage.organisationsName(), anfrage.rolle(), jetzt.minusSeconds(600));
        boolean neu = bestehende.isEmpty();
        PilotAnfrageEntity entity = bestehende.orElseGet(() -> anfragen.saveAndFlush(new PilotAnfrageEntity(anfrage)));
        if (neu) {
            entity.setAnfangsstatus(startStatus);
        }
        if (eingeladenVonSponsorId != null) {
            entity.setzeEinladendenSponsor(organisationen.getReferenceById(eingeladenVonSponsorId));
        }
        entity.aktualisiere(anfrage);
        anfragen.saveAndFlush(entity);

        EinwilligungEntity gespeicherteEinwilligung = einwilligungen.saveAndFlush(
                new EinwilligungEntity(entity.getId(), einwilligung));
        entity.setEinwilligungId(gespeicherteEinwilligung.getId());
        anfragen.saveAndFlush(entity);
        return entity.getId();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PilotAnfrageVerwaltungView> findeAlle(PilotAnfrageStatus status) {
        List<PilotAnfrageEntity> entities = status == null
                ? anfragen.findAllByOrderByEingereichtAmAsc()
                : anfragen.findByStatusOrderByEingereichtAmAsc(status.name());
        return entities.stream().map(PilotAnfrageEntity::verwaltungsView).toList();
    }

    @Override
    public Optional<PilotAnfrageVerwaltungView> findeNachIdFuerUpdate(UUID id) {
        return anfragen.findeNachIdFuerUpdate(id).map(PilotAnfrageEntity::verwaltungsView);
    }

    @Override
    public void speichereEntscheid(
            UUID id, PilotAnfrageStatus status, String grund, UUID organisationId, Instant geaendertAm) {
        PilotAnfrageEntity entity = anfragen.findeNachIdFuerUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Pilot-Anfrage wurde nicht gefunden."));
        entity.speichereEntscheid(status, grund, organisationId, geaendertAm);
    }

    @Override
    @Transactional
    public int loescheAbgeschlosseneVor(Instant stichtag, int stapelgroesse) {
        List<PilotAnfrageEntity> abgelaufene = anfragen.findeAbgelaufeneAbgeschlossene(
                stichtag, PageRequest.of(0, stapelgroesse));
        if (abgelaufene.isEmpty()) {
            return 0;
        }
        List<UUID> ids = abgelaufene.stream().map(PilotAnfrageEntity::getId).toList();
        paketEntwuerfe.loescheFuerPilotAnfragen(ids);
        pilotEinladungen.loescheFuerPilotAnfragen(ids);
        anfragen.deleteAllByIdInBatch(ids);
        einwilligungen.loescheFuerPilotAnfragen(ids);
        return ids.size();
    }
}
