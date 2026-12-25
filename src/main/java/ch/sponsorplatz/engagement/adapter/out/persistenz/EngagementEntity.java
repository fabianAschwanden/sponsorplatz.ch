package ch.sponsorplatz.engagement.adapter.out.persistenz;

import ch.sponsorplatz.engagement.application.EngagementAnsicht;
import ch.sponsorplatz.engagement.application.EngagementGegenleistungAnsicht;
import ch.sponsorplatz.engagement.application.EngagementSchaufensterDatensatz;
import ch.sponsorplatz.engagement.application.EngagementSchaufensterPflegeAnsicht;
import ch.sponsorplatz.engagement.application.EngagementSchaufensterSponsor;
import ch.sponsorplatz.engagement.domain.Engagement;
import ch.sponsorplatz.engagement.domain.EngagementGegenleistung;
import ch.sponsorplatz.engagement.domain.EngagementStatus;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.projekt.SponsoringPaket;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "engagement")
public class EngagementEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "verein_org_id", nullable = false)
    private Organisation verein;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sponsor_org_id", nullable = false)
    private Organisation sponsor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paket_id", nullable = false)
    private SponsoringPaket paket;

    @Column(name = "anfrage_id", nullable = false, unique = true, updatable = false)
    private UUID anfrageId;

    @Column(name = "laufzeit_von")
    private LocalDate laufzeitVon;

    @Column(name = "laufzeit_bis")
    private LocalDate laufzeitBis;

    @Column(name = "erinnerung_gesendet_am")
    private Instant erinnerungGesendetAm;

    @Column(name = "erinnerung_mail_gesendet_am")
    private Instant erinnerungMailGesendetAm;

    @Column(name = "erinnerung_mail_sperre_token")
    private UUID erinnerungMailSperreToken;

    @Column(name = "erinnerung_mail_sperre_bis")
    private Instant erinnerungMailSperreBis;

    @Column(name = "betrag_chf", precision = 12, scale = 2)
    private BigDecimal betragChf;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private EngagementStatus status;

    @Column(name = "veroeffentlicht", nullable = false)
    private boolean veroeffentlicht;

    @Column(name = "schaufenster_freigegeben", nullable = false)
    private boolean schaufensterFreigegeben;

    @Column(name = "schaufenster_bringt_verein", length = 280)
    private String schaufensterBringtVerein;

    @Column(name = "schaufenster_bringt_sponsor", length = 280)
    private String schaufensterBringtSponsor;

    @Column(name = "schaufenster_bringt_mitglieder", length = 280)
    private String schaufensterBringtMitglieder;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant erstelltAm;

    @Column(name = "updated_at", nullable = false)
    private Instant aktualisiertAm;

    @OneToMany(mappedBy = "engagement", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<EngagementGegenleistungEntity> gegenleistungen = new ArrayList<>();

    @OneToMany(mappedBy = "engagement")
    private List<EngagementBeteiligungEntity> beteiligungen = new ArrayList<>();

    protected EngagementEntity() {
    }

    UUID getId() {
        return id;
    }

    EngagementEntity(Engagement engagement,
                     Organisation verein,
                     Organisation sponsor,
                     SponsoringPaket paket,
                     UUID anfrageId) {
        this.id = engagement.id();
        this.verein = verein;
        this.sponsor = sponsor;
        this.paket = paket;
        this.anfrageId = anfrageId;
        this.laufzeitVon = engagement.laufzeitVon();
        this.laufzeitBis = engagement.laufzeitBis();
        this.betragChf = engagement.betragChf();
        this.status = engagement.status();
        this.veroeffentlicht = engagement.veroeffentlicht();
        this.erstelltAm = engagement.erstelltAm();
        this.aktualisiertAm = engagement.aktualisiertAm();
        this.gegenleistungen = engagement.gegenleistungen().stream()
                .map(gegenleistung -> new EngagementGegenleistungEntity(this, gegenleistung))
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    }

    EngagementAnsicht zuAnsicht() {
        return new EngagementAnsicht(
                id,
                anfrageId,
                verein.getId(),
                verein.getName(),
                verein.getSlug(),
                verein.getBranche() == null ? null : verein.getBranche().name(),
                verein.getPostleitzahl(),
                verein.getOrt(),
                verein.isBeispiel(),
                sponsor.getId(),
                sponsor.getName(),
                sponsor.getSlug(),
                sponsor.isBeispiel(),
                paket.getId(),
                paket.getName(),
                paket.getProjekt().getId(),
                paket.getProjekt().getName(),
                paket.getProjekt().getSlug(),
                paket.getProjekt().getOrt(),
                laufzeitVon,
                laufzeitBis,
                betragChf,
                status,
                veroeffentlicht,
                erstelltAm,
                gegenleistungen.stream()
                        .sorted(java.util.Comparator.comparingInt(EngagementGegenleistungEntity::position))
                        .map(EngagementGegenleistungEntity::zuDomain)
                        .map(EngagementEntity::gegenleistungAnsicht)
                        .toList());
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

    Engagement zuDomain() {
        return new Engagement(
                id, anfrageId, verein.getId(), sponsor.getId(), paket.getId(),
                laufzeitVon, laufzeitBis, betragChf, status, veroeffentlicht, erstelltAm, aktualisiertAm,
                gegenleistungen.stream()
                        .sorted(java.util.Comparator.comparingInt(EngagementGegenleistungEntity::position))
                        .map(EngagementGegenleistungEntity::zuDomain)
                        .toList());
    }

    EngagementSchaufensterDatensatz zuSchaufensterDatensatz() {
        List<EngagementSchaufensterSponsor> sichtbareSponsoren = new ArrayList<>();
        sichtbareSponsoren.add(new EngagementSchaufensterSponsor(
                sponsor.getName(), sponsor.getSlug(), sponsor.isBeispiel()));
        beteiligungen.stream()
                .filter(EngagementBeteiligungEntity::istOeffentlicheZusage)
                .map(EngagementBeteiligungEntity::zuSchaufensterSponsor)
                .sorted(java.util.Comparator.comparing(EngagementSchaufensterSponsor::name))
                .forEach(sichtbareSponsoren::add);
        return new EngagementSchaufensterDatensatz(
                id,
                verein.getName(),
                verein.getSlug(),
                verein.getPostleitzahl(),
                verein.isBeispiel(),
                sichtbareSponsoren,
                schaufensterBringtVerein,
                schaufensterBringtSponsor,
                schaufensterBringtMitglieder,
                laufzeitVon,
                laufzeitBis);
    }

    EngagementSchaufensterPflegeAnsicht zuSchaufensterPflegeAnsicht() {
        return new EngagementSchaufensterPflegeAnsicht(
                schaufensterFreigegeben,
                schaufensterBringtVerein,
                schaufensterBringtSponsor,
                schaufensterBringtMitglieder);
    }

    void setzeSchaufenster(
            boolean freigegeben,
            String bringtVerein,
            String bringtSponsor,
            String bringtMitglieder) {
        schaufensterFreigegeben = freigegeben;
        schaufensterBringtVerein = bringtVerein;
        schaufensterBringtSponsor = bringtSponsor;
        schaufensterBringtMitglieder = bringtMitglieder;
    }
}
