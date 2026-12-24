package ch.sponsorplatz.engagement.adapter.out.persistenz;

import ch.sponsorplatz.engagement.domain.EngagementGegenleistung;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

@Entity
@Table(name = "engagement_gegenleistung")
public class EngagementGegenleistungEntity {

    @EmbeddedId
    private EngagementGegenleistungId id;

    @MapsId("engagementId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "engagement_id", nullable = false)
    private EngagementEntity engagement;

    @Column(name = "typ_code", nullable = false, length = 40)
    private String typCode;

    @Column(name = "aktiv", nullable = false)
    private boolean aktiv;

    @Column(name = "reichweite_personen", nullable = false)
    private int reichweitePersonen;

    @Column(name = "reichweite_text", length = 200)
    private String reichweiteText;

    @Column(name = "verfuegbarkeit", nullable = false, length = 200)
    private String verfuegbarkeit;

    protected EngagementGegenleistungEntity() {
    }

    EngagementGegenleistungEntity(EngagementEntity engagement, EngagementGegenleistung gegenleistung) {
        this.id = new EngagementGegenleistungId(engagement.getId(), gegenleistung.position());
        this.engagement = engagement;
        this.typCode = gegenleistung.typCode();
        this.aktiv = gegenleistung.aktiv();
        this.reichweitePersonen = gegenleistung.reichweitePersonen();
        this.reichweiteText = gegenleistung.reichweiteText();
        this.verfuegbarkeit = gegenleistung.verfuegbarkeit();
    }

    EngagementGegenleistung zuDomain() {
        return new EngagementGegenleistung(
                typCode, aktiv, reichweitePersonen, reichweiteText, verfuegbarkeit, id.getPosition());
    }

    int position() {
        return id.getPosition();
    }
}
