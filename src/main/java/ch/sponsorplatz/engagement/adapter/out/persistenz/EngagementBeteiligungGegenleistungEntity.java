package ch.sponsorplatz.engagement.adapter.out.persistenz;

import ch.sponsorplatz.engagement.domain.EngagementGegenleistung;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.util.UUID;

@Entity
@Table(name = "engagement_beteiligung_gegenleistung",
        uniqueConstraints = @UniqueConstraint(columnNames = {"beteiligung_id", "position"}))
public class EngagementBeteiligungGegenleistungEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "beteiligung_id", nullable = false, updatable = false)
    private EngagementBeteiligungEntity beteiligung;

    @Column(name = "position", nullable = false)
    private int position;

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

    protected EngagementBeteiligungGegenleistungEntity() {
    }

    EngagementBeteiligungGegenleistungEntity(
            EngagementBeteiligungEntity beteiligung, EngagementGegenleistung gegenleistung) {
        this.beteiligung = beteiligung;
        this.position = gegenleistung.position();
        this.typCode = gegenleistung.typCode();
        this.aktiv = gegenleistung.aktiv();
        this.reichweitePersonen = gegenleistung.reichweitePersonen();
        this.reichweiteText = gegenleistung.reichweiteText();
        this.verfuegbarkeit = gegenleistung.verfuegbarkeit();
    }

    EngagementGegenleistung zuDomain() {
        return new EngagementGegenleistung(
                typCode, aktiv, reichweitePersonen, reichweiteText, verfuegbarkeit, position);
    }

    int position() {
        return position;
    }
}
