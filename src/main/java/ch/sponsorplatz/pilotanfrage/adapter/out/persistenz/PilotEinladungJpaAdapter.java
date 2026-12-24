package ch.sponsorplatz.pilotanfrage.adapter.out.persistenz;

import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageEinladungBezug;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageEinladungPort;
import ch.sponsorplatz.pilotanfrage.application.PilotEinladungAblage;
import ch.sponsorplatz.pilotanfrage.application.PilotEinladungTokenPort;
import ch.sponsorplatz.pilotanfrage.domain.PilotEinladung;
import ch.sponsorplatz.pilotanfrage.domain.PilotEinladungStatus;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class PilotEinladungJpaAdapter implements PilotEinladungAblage, PilotAnfrageEinladungPort {

    private final PilotEinladungRepository einladungen;
    private final OrganisationRepository organisationen;
    private final PilotEinladungTokenPort tokens;

    public PilotEinladungJpaAdapter(
            PilotEinladungRepository einladungen,
            OrganisationRepository organisationen,
            PilotEinladungTokenPort tokens) {
        this.einladungen = einladungen;
        this.organisationen = organisationen;
        this.tokens = tokens;
    }

    @Override
    @Transactional
    public long sperreSponsorUndZaehleSeit(UUID sponsorOrganisationId, Instant tagesanfang) {
        organisationen.findeNachIdFuerUpdate(sponsorOrganisationId)
                .orElseThrow(() -> new IllegalArgumentException("Sponsor-Organisation wurde nicht gefunden."));
        return einladungen.countBySponsorOrganisation_IdAndErstelltAmGreaterThanEqual(
                sponsorOrganisationId, tagesanfang);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hatOffeneEinladung(UUID sponsorOrganisationId, String email) {
        return einladungen.existsBySponsorOrganisation_IdAndEmailAndStatus(
                sponsorOrganisationId, email, PilotEinladungStatus.OFFEN);
    }

    @Override
    @Transactional
    public UUID speichere(PilotEinladung einladung) {
        PilotEinladungEntity entity = einladungen.findById(einladung.id())
                .orElseGet(() -> new PilotEinladungEntity(
                        einladung,
                        organisationen.getReferenceById(einladung.sponsorOrganisationId())));
        entity.aktualisiere(einladung);
        return einladungen.save(entity).zuDomain().id();
    }

    @Override
    @Transactional
    public Optional<PilotEinladung> findeNachIdFuerUpdate(UUID id) {
        return einladungen.findeNachIdFuerUpdate(id).map(PilotEinladungEntity::zuDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PilotEinladung> findeAlleFuerSponsor(UUID sponsorOrganisationId) {
        return einladungen.findAllBySponsorOrganisation_IdOrderByErstelltAmDesc(sponsorOrganisationId).stream()
                .map(PilotEinladungEntity::zuDomain)
                .toList();
    }

    @Override
    @Transactional
    public void bereinigeAbgelaufene(Instant jetzt) {
        einladungen.bereinigeAbgelaufene(jetzt);
    }

    @Override
    @Transactional
    public Optional<PilotAnfrageEinladungBezug> findeFuerToken(String token, Instant jetzt) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        Optional<PilotEinladungEntity> gefunden = einladungen.findeNachTokenHashFuerUpdate(tokens.hashe(token));
        if (gefunden.isEmpty()) {
            return Optional.empty();
        }
        PilotEinladung einladung = gefunden.get().zuDomain();
        if (!einladung.istOffen(jetzt)) {
            if (einladung.status() == PilotEinladungStatus.OFFEN) {
                gefunden.get().aktualisiere(einladung.laufeAb());
            }
            return Optional.empty();
        }
        return Optional.of(new PilotAnfrageEinladungBezug(
                einladung.id(), einladung.sponsorOrganisationId(),
                gefunden.get().sponsorName()));
    }

    @Override
    @Transactional
    public void akzeptiere(UUID einladungId, UUID pilotAnfrageId, Instant jetzt) {
        PilotEinladungEntity entity = einladungen.findeNachIdFuerUpdate(einladungId)
                .orElseThrow(() -> new IllegalStateException("Die Einladung ist nicht mehr verfügbar."));
        PilotEinladung angenommen = entity.zuDomain().akzeptiere(pilotAnfrageId, jetzt);
        entity.aktualisiere(angenommen);
    }
}
