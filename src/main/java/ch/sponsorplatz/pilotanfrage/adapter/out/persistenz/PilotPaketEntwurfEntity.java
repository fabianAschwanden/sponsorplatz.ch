package ch.sponsorplatz.pilotanfrage.adapter.out.persistenz;

import ch.sponsorplatz.pilotanfrage.domain.PilotPaketEntwurf;
import ch.sponsorplatz.pilotanfrage.domain.PilotPaketEntwurfStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "paket_entwurf")
public class PilotPaketEntwurfEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(name = "pilot_anfrage_id", nullable = false, unique = true)
    private UUID pilotAnfrageId;

    @Column(name = "organisation_id", nullable = false)
    private UUID organisationId;

    @Column(name = "paketname", length = 120)
    private String paketname;

    @Column(name = "gegenleistungen", length = 1000)
    private String gegenleistungen;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PilotPaketEntwurfStatus status;

    @Column(name = "erstellt_am", nullable = false)
    private Instant erstelltAm;

    @Column(name = "uebernommen_am")
    private Instant uebernommenAm;

    @Column(name = "verworfen_am")
    private Instant verworfenAm;

    @Transient
    private boolean neu = true;

    protected PilotPaketEntwurfEntity() {
    }

    public PilotPaketEntwurfEntity(PilotPaketEntwurf entwurf) {
        id = entwurf.id();
        pilotAnfrageId = entwurf.pilotAnfrageId();
        organisationId = entwurf.organisationId();
        paketname = entwurf.paketname();
        gegenleistungen = entwurf.gegenleistungen();
        status = entwurf.status();
        erstelltAm = entwurf.erstelltAm();
        uebernommenAm = entwurf.uebernommenAm();
        verworfenAm = entwurf.verworfenAm();
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return neu;
    }

    @PostLoad
    @PostPersist
    void alsBestehendMarkieren() {
        neu = false;
    }

    public void aktualisiere(PilotPaketEntwurf entwurf) {
        paketname = entwurf.paketname();
        gegenleistungen = entwurf.gegenleistungen();
        status = entwurf.status();
        erstelltAm = entwurf.erstelltAm();
        uebernommenAm = entwurf.uebernommenAm();
        verworfenAm = entwurf.verworfenAm();
    }

    public PilotPaketEntwurf alsDomain() {
        return new PilotPaketEntwurf(
                id, pilotAnfrageId, organisationId, paketname, gegenleistungen,
                status, erstelltAm, uebernommenAm, verworfenAm);
    }
}
