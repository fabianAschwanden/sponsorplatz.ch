package ch.sponsorplatz.anlass.adapter.out.persistenz;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class AnlassTeilnahmeId implements Serializable {

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "losnummer", nullable = false, length = 12)
    private String losnummer;

    protected AnlassTeilnahmeId() {
    }

    AnlassTeilnahmeId(UUID eventId, String losnummer) {
        this.eventId = eventId;
        this.losnummer = losnummer;
    }

    public UUID getEventId() {
        return eventId;
    }

    public String getLosnummer() {
        return losnummer;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof AnlassTeilnahmeId that)) {
            return false;
        }
        return Objects.equals(eventId, that.eventId) && Objects.equals(losnummer, that.losnummer);
    }

    @Override
    public int hashCode() {
        return Objects.hash(eventId, losnummer);
    }
}
