package ch.sponsorplatz.organisation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "organisations_loeschauftrag")
public class OrganisationsLoeschauftrag {

    @Id
    private UUID id;

    @Column(name = "organisation_id", nullable = false)
    private UUID organisationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private OrganisationsLoeschauftragStatus status;

    @Column(name = "angefordert_am", nullable = false)
    private Instant angefordertAm;

    @Column(name = "ausgefuehrt_am")
    private Instant ausgefuehrtAm;

    protected OrganisationsLoeschauftrag() {
    }

    OrganisationsLoeschauftrag(UUID organisationId, Instant angefordertAm) {
        this.id = UUID.randomUUID();
        this.organisationId = organisationId;
        this.status = OrganisationsLoeschauftragStatus.OFFEN;
        this.angefordertAm = angefordertAm;
    }

    public UUID getId() { return id; }
    public UUID getOrganisationId() { return organisationId; }
    public OrganisationsLoeschauftragStatus getStatus() { return status; }
    public Instant getAngefordertAm() { return angefordertAm; }
    public Instant getAusgefuehrtAm() { return ausgefuehrtAm; }

    void alsAusgefuehrtMarkieren(Instant zeitpunkt) {
        status = OrganisationsLoeschauftragStatus.AUSGEFUEHRT;
        ausgefuehrtAm = zeitpunkt;
    }
}
