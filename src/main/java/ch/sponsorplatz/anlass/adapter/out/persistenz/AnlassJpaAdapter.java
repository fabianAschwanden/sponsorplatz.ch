package ch.sponsorplatz.anlass.adapter.out.persistenz;

import ch.sponsorplatz.anlass.application.AnlassAblage;
import ch.sponsorplatz.anlass.application.AnlassDaten;
import ch.sponsorplatz.anlass.domain.Kurzlink;
import ch.sponsorplatz.anlass.domain.Losnummer;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.projekt.Event;
import ch.sponsorplatz.projekt.EventRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class AnlassJpaAdapter implements AnlassAblage {

    private static final List<OrgStatus> OEFFENTLICHE_ORG_STATUS =
            List.of(OrgStatus.VERIFIED, OrgStatus.ACTIVE);

    private final EventRepository events;
    private final AnlassTeilnahmeRepository teilnahmen;

    public AnlassJpaAdapter(EventRepository events, AnlassTeilnahmeRepository teilnahmen) {
        this.events = events;
        this.teilnahmen = teilnahmen;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AnlassDaten> findeVerwaltung(UUID eventId, UUID vereinId) {
        return events.findByIdAndOrgId(eventId, vereinId).map(this::daten);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AnlassDaten> findeUndSperre(UUID eventId, UUID vereinId) {
        return events.findeUndSperreNachOrg(eventId, vereinId).map(this::daten);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AnlassDaten> findeOeffentlicheSeite(String kurzlink) {
        return events.findeOeffentlichenAnlass(kurzlink, OEFFENTLICHE_ORG_STATUS).map(this::daten);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existiertKurzlink(Kurzlink kurzlink) {
        return events.existsByKurzlink(kurzlink.wert());
    }

    @Override
    @Transactional
    public AnlassDaten konfiguriere(
            UUID eventId,
            UUID vereinId,
            boolean oeffentlich,
            String kurzlink,
            String angeboteAmStand,
            UUID engagementId,
            boolean wettbewerbAktiv) {
        Event event = events.findByIdAndOrgId(eventId, vereinId)
                .orElseThrow(() -> new IllegalStateException("Anlass nicht gefunden."));
        event.setOeffentlich(oeffentlich);
        event.setKurzlink(kurzlink);
        event.setAngeboteAmStand(angeboteAmStand);
        event.setEngagementId(engagementId);
        event.setWettbewerbAktiv(wettbewerbAktiv);
        return daten(events.saveAndFlush(event));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Losnummer> findeTeilnahmen(UUID eventId) {
        return teilnahmen.findeLosnummern(eventId).stream().map(Losnummer::new).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existiertLosnummer(UUID eventId, Losnummer losnummer) {
        return teilnahmen.existiert(eventId, losnummer.wert());
    }

    @Override
    @Transactional
    public void speichereTeilnahme(UUID eventId, Losnummer losnummer, Instant zeitpunkt) {
        teilnahmen.saveAndFlush(new AnlassTeilnahmeEntity(eventId, losnummer.wert(), zeitpunkt));
    }

    @Override
    @Transactional
    public void speichereZiehung(UUID eventId, Losnummer gewinnnummer, Instant zeitpunkt) {
        Event event = events.findById(eventId)
                .orElseThrow(() -> new IllegalStateException("Anlass nicht gefunden."));
        if (event.getWettbewerbGewinnnummer() != null) {
            throw new IllegalStateException("Die Gewinnnummer wurde bereits gezogen.");
        }
        event.setWettbewerbGewinnnummer(gewinnnummer.wert());
        event.setWettbewerbGezogenAm(zeitpunkt);
        events.saveAndFlush(event);
    }

    private AnlassDaten daten(Event event) {
        return new AnlassDaten(
                event.getId(),
                event.getOrg().getId(),
                event.getOrg().getName(),
                event.getName(),
                event.getDatum(),
                event.getOrt(),
                event.isOeffentlich(),
                event.getKurzlink(),
                event.getAngeboteAmStand(),
                event.getEngagementId(),
                event.isWettbewerbAktiv(),
                event.getWettbewerbGewinnnummer(),
                event.getWettbewerbGezogenAm(),
                teilnahmen.countByEventId(event.getId()));
    }
}
