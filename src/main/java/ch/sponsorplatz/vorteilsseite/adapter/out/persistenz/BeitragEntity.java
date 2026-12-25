package ch.sponsorplatz.vorteilsseite.adapter.out.persistenz;

import ch.sponsorplatz.vorteilsseite.domain.Beitrag;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "beitrag")
public class BeitragEntity {

    @Id
    private UUID id;

    @Column(name = "vorteilsseite_id", nullable = false)
    private UUID vorteilsseiteId;

    @Column(name = "autor_organisation_id", nullable = false)
    private UUID autorOrganisationId;

    @Column(name = "titel", nullable = false, length = 120)
    private String titel;

    @Column(name = "text", nullable = false, columnDefinition = "TEXT")
    private String text;

    @Column(name = "datum", nullable = false)
    private LocalDate datum;

    @Column(name = "foto_id")
    private UUID fotoId;

    @Column(name = "foto_alternativtext", length = 500)
    private String fotoAlternativtext;

    @Column(name = "erstellt_am", nullable = false, updatable = false)
    private Instant erstelltAm;

    @Column(name = "geaendert_am", nullable = false)
    private Instant geaendertAm;

    protected BeitragEntity() {
    }

    BeitragEntity(Beitrag beitrag) {
        id = beitrag.id();
        vorteilsseiteId = beitrag.vorteilsseiteId();
        autorOrganisationId = beitrag.autorOrganisationId();
        titel = beitrag.titel();
        text = beitrag.text();
        datum = beitrag.datum();
        fotoId = beitrag.fotoId();
        fotoAlternativtext = beitrag.fotoAlternativtext();
        erstelltAm = beitrag.erstelltAm();
        geaendertAm = beitrag.geaendertAm();
    }

    Beitrag alsDomain() {
        return new Beitrag(
                id, vorteilsseiteId, autorOrganisationId, titel, text, datum,
                fotoId, fotoAlternativtext, erstelltAm, geaendertAm);
    }
}
