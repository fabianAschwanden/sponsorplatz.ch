package ch.sponsorplatz.engagement.adapter.out.persistenz;

import ch.sponsorplatz.engagement.application.EngagementBeteiligungAnsicht;
import ch.sponsorplatz.engagement.application.EngagementGegenleistungAnsicht;
import ch.sponsorplatz.engagement.application.EngagementSchaufensterSponsor;
import ch.sponsorplatz.engagement.domain.EngagementBeteiligung;
import ch.sponsorplatz.engagement.domain.EngagementBeteiligungStatus;
import ch.sponsorplatz.engagement.domain.EngagementGegenleistung;
import ch.sponsorplatz.organisation.Organisation;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "engagement_beteiligung")
public class EngagementBeteiligungEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "engagement_id", nullable = false, updatable = false)
    private EngagementEntity engagement;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sponsor_org_id", nullable = false, updatable = false)
    private Organisation sponsor;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private EngagementBeteiligungStatus status;

    @Column(name = "betrag_chf", precision = 12, scale = 2)
    private BigDecimal betragChf;

    @Column(name = "eingeladen_am", nullable = false, updatable = false)
    private Instant eingeladenAm;

    @Column(name = "entschieden_am")
    private Instant entschiedenAm;

    @OneToMany(mappedBy = "beteiligung", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<EngagementBeteiligungGegenleistungEntity> gegenleistungen = new ArrayList<>();

    protected EngagementBeteiligungEntity() {
    }

    EngagementBeteiligungEntity(
            EngagementBeteiligung beteiligung,
            EngagementEntity engagement,
            Organisation sponsor) {
        this.id = beteiligung.id();
        this.engagement = engagement;
        this.sponsor = sponsor;
        setzeWerte(beteiligung);
        this.gegenleistungen.addAll(beteiligung.gegenleistungen().stream()
                .map(gegenleistung -> new EngagementBeteiligungGegenleistungEntity(this, gegenleistung))
                .toList());
    }

    void setzeWerte(EngagementBeteiligung beteiligung) {
        this.status = beteiligung.status();
        this.betragChf = beteiligung.betragChf();
        this.eingeladenAm = beteiligung.eingeladenAm();
        this.entschiedenAm = beteiligung.entschiedenAm();
    }

    EngagementBeteiligung zuDomain() {
        return new EngagementBeteiligung(
                id,
                engagement.getId(),
                sponsor.getId(),
                status,
                betragChf,
                eingeladenAm,
                entschiedenAm,
                gegenleistungen.stream()
                        .sorted(java.util.Comparator.comparingInt(
                                EngagementBeteiligungGegenleistungEntity::position))
                        .map(EngagementBeteiligungGegenleistungEntity::zuDomain)
                        .toList());
    }

    EngagementBeteiligungAnsicht zuAnsicht() {
        return new EngagementBeteiligungAnsicht(
                id,
                sponsor.getId(),
                sponsor.getName(),
                sponsor.getSlug(),
                status,
                betragChf,
                eingeladenAm,
                entschiedenAm,
                gegenleistungen.stream()
                        .sorted(java.util.Comparator.comparingInt(
                                EngagementBeteiligungGegenleistungEntity::position))
                        .map(EngagementBeteiligungGegenleistungEntity::zuDomain)
                        .map(EngagementBeteiligungEntity::gegenleistungAnsicht)
                        .toList());
    }

    boolean istOeffentlicheZusage() {
        return status == EngagementBeteiligungStatus.ZUGESAGT
                && sponsor.getStatus() != null
                && sponsor.getStatus().istSichtbar();
    }

    EngagementSchaufensterSponsor zuSchaufensterSponsor() {
        return new EngagementSchaufensterSponsor(sponsor.getName(), sponsor.getSlug(), sponsor.isBeispiel());
    }

    private static EngagementGegenleistungAnsicht gegenleistungAnsicht(EngagementGegenleistung gegenleistung) {
        return new EngagementGegenleistungAnsicht(
                gegenleistung.typCode(),
                gegenleistung.aktiv(),
                gegenleistung.reichweitePersonen(),
                gegenleistung.reichweiteText(),
                gegenleistung.verfuegbarkeit(),
                gegenleistung.position());
    }
}
