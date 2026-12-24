package ch.sponsorplatz.pilotanfrage.adapter.out.persistenz;

import ch.sponsorplatz.pilotanfrage.domain.PilotEinladung;
import ch.sponsorplatz.pilotanfrage.domain.PilotEinladungStatus;
import ch.sponsorplatz.organisation.Organisation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "pilot_einladung")
public class PilotEinladungEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sponsor_organisation_id", nullable = false)
    private Organisation sponsorOrganisation;

    @Column(name = "vereins_name", nullable = false, length = 150)
    private String vereinsName;

    @Column(name = "email", length = 254)
    private String email;

    @Column(name = "nachricht", length = 300)
    private String nachricht;

    @Column(name = "token_hash", length = 64, unique = true)
    private String tokenHash;

    @Column(name = "erstellt_am", nullable = false, updatable = false)
    private Instant erstelltAm;

    @Column(name = "gueltig_bis", nullable = false)
    private Instant gueltigBis;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PilotEinladungStatus status;

    @Column(name = "pilot_anfrage_id")
    private UUID pilotAnfrageId;

    protected PilotEinladungEntity() {
    }

    public PilotEinladungEntity(PilotEinladung einladung, Organisation sponsorOrganisation) {
        this.id = einladung.id();
        this.sponsorOrganisation = sponsorOrganisation;
        aktualisiere(einladung);
        this.erstelltAm = einladung.erstelltAm();
    }

    public void aktualisiere(PilotEinladung einladung) {
        vereinsName = einladung.vereinsName();
        email = einladung.email();
        nachricht = einladung.nachricht();
        tokenHash = einladung.tokenHash();
        gueltigBis = einladung.gueltigBis();
        status = einladung.status();
        pilotAnfrageId = einladung.pilotAnfrageId();
    }

    public PilotEinladung zuDomain() {
        return new PilotEinladung(id, sponsorOrganisation.getId(), vereinsName, email, nachricht, tokenHash,
                erstelltAm, gueltigBis, status, pilotAnfrageId);
    }

    public String sponsorName() {
        return sponsorOrganisation.getName();
    }
}
