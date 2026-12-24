package ch.sponsorplatz.engagement.adapter.out.persistenz;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class EngagementGegenleistungId implements Serializable {

    @Column(name = "engagement_id", nullable = false)
    private UUID engagementId;

    @Column(name = "position", nullable = false)
    private int position;

    protected EngagementGegenleistungId() {
    }

    EngagementGegenleistungId(UUID engagementId, int position) {
        this.engagementId = engagementId;
        this.position = position;
    }

    public UUID getEngagementId() {
        return engagementId;
    }

    public int getPosition() {
        return position;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof EngagementGegenleistungId that)) return false;
        return position == that.position && Objects.equals(engagementId, that.engagementId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(engagementId, position);
    }
}
