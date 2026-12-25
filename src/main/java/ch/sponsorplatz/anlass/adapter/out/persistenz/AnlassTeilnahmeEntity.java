package ch.sponsorplatz.anlass.adapter.out.persistenz;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Column;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "event_teilnahme")
public class AnlassTeilnahmeEntity {

    @EmbeddedId
    private AnlassTeilnahmeId id;

    @Column(name = "erstellt_am", nullable = false)
    private Instant erstelltAm;

    protected AnlassTeilnahmeEntity() {
    }

    AnlassTeilnahmeEntity(UUID eventId, String losnummer, Instant erstelltAm) {
        this.id = new AnlassTeilnahmeId(eventId, losnummer);
        this.erstelltAm = erstelltAm;
    }

    AnlassTeilnahmeId getId() {
        return id;
    }

    Instant getErstelltAm() {
        return erstelltAm;
    }
}
