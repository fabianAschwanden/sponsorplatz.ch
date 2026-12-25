package ch.sponsorplatz.anlass.application;

import ch.sponsorplatz.anlass.domain.Kurzlink;
import ch.sponsorplatz.anlass.domain.Losnummer;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AnlassAblage {

    Optional<AnlassDaten> findeVerwaltung(UUID eventId, UUID vereinId);

    Optional<AnlassDaten> findeUndSperre(UUID eventId, UUID vereinId);

    Optional<AnlassDaten> findeOeffentlicheSeite(String kurzlink);

    boolean existiertKurzlink(Kurzlink kurzlink);

    AnlassDaten konfiguriere(
            UUID eventId,
            UUID vereinId,
            boolean oeffentlich,
            String kurzlink,
            String angeboteAmStand,
            UUID engagementId,
            boolean wettbewerbAktiv);

    List<Losnummer> findeTeilnahmen(UUID eventId);

    boolean existiertLosnummer(UUID eventId, Losnummer losnummer);

    void speichereTeilnahme(UUID eventId, Losnummer losnummer, Instant zeitpunkt);

    void speichereZiehung(UUID eventId, Losnummer gewinnnummer, Instant zeitpunkt);
}
