package ch.sponsorplatz.lead.adapter.out.persistenz;

import ch.sponsorplatz.lead.application.LeadUebersicht;
import ch.sponsorplatz.lead.domain.Lead;
import ch.sponsorplatz.lead.domain.LeadQuelle;
import ch.sponsorplatz.lead.domain.LeadStatus;
import ch.sponsorplatz.lead.domain.LeadStatusAenderung;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lead")
public class LeadEntity {

    @Id
    private UUID id;

    @Column(name = "besitzende_organisation_id", nullable = false)
    private UUID besitzendeOrganisationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "quelle", nullable = false, length = 20)
    private LeadQuelle quelle;

    @Column(name = "bezug_art", nullable = false, length = 40)
    private String bezugArt;

    @Column(name = "bezug_id", nullable = false)
    private UUID bezugId;

    @Column(name = "vorname", nullable = false, length = 80)
    private String vorname;

    @Column(name = "nachname", nullable = false, length = 80)
    private String nachname;

    @Column(name = "telefon", length = 40)
    private String telefon;

    @Column(name = "email", length = 254)
    private String email;

    @Column(name = "einwilligung_id", nullable = false)
    private UUID einwilligungId;

    @Column(name = "erstellt_am", nullable = false)
    private Instant erstelltAm;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private LeadStatus status;

    @Column(name = "status_geaendert_am", nullable = false)
    private Instant statusGeaendertAm;

    @Column(name = "widerrufs_token_hash", nullable = false, length = 64)
    private String widerrufsTokenHash;

    protected LeadEntity() {
    }

    LeadEntity(Lead lead, UUID einwilligungId) {
        id = lead.id();
        besitzendeOrganisationId = lead.besitzendeOrganisationId();
        quelle = lead.quelle();
        bezugArt = lead.bezugArt();
        bezugId = lead.bezugId();
        vorname = lead.vorname();
        nachname = lead.nachname();
        telefon = lead.telefon();
        email = lead.email();
        this.einwilligungId = einwilligungId;
        erstelltAm = lead.erstelltAm();
        status = LeadStatus.NEU;
        statusGeaendertAm = lead.erstelltAm();
        widerrufsTokenHash = lead.widerrufsTokenHash();
    }

    LeadUebersicht uebersicht() {
        return new LeadUebersicht(
                id, quelle, bezugArt, bezugId, vorname, nachname, telefon, email, erstelltAm,
                status, statusGeaendertAm);
    }

    LeadStatusAenderung statusAenderung() {
        return new LeadStatusAenderung(status, statusGeaendertAm);
    }

    void setzeStatus(LeadStatusAenderung statusAenderung) {
        status = statusAenderung.status();
        statusGeaendertAm = statusAenderung.geaendertAm();
    }

    UUID id() {
        return id;
    }

    UUID einwilligungId() {
        return einwilligungId;
    }
}
