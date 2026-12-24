package ch.sponsorplatz.vorteilsseite.adapter.out.persistenz;

import ch.sponsorplatz.vorteilsseite.domain.Vorteil;
import ch.sponsorplatz.vorteilsseite.domain.VorteilArt;
import ch.sponsorplatz.vorteilsseite.domain.VorteilZielgruppe;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "vorteil")
public class VorteilEntity {

    @Id
    private UUID id;

    @Column(name = "vorteilsseite_id", nullable = false)
    private UUID vorteilsseiteId;

    @Enumerated(EnumType.STRING)
    @Column(name = "art", nullable = false, length = 32)
    private VorteilArt art;

    @Column(name = "titel", nullable = false, length = 160)
    private String titel;

    @Column(name = "kurztext", nullable = false, columnDefinition = "TEXT")
    private String kurztext;

    @Enumerated(EnumType.STRING)
    @Column(name = "zielgruppe", nullable = false, length = 16)
    private VorteilZielgruppe zielgruppe;

    @Column(name = "hinweis_partnerin", nullable = false, columnDefinition = "TEXT")
    private String hinweisPartnerin;

    @Column(name = "hinweis_anderswo", nullable = false, columnDefinition = "TEXT")
    private String hinweisAnderswo;

    @Column(name = "gueltig_bis")
    private LocalDate gueltigBis;

    @Column(name = "position", nullable = false)
    private int position;

    protected VorteilEntity() {
    }

    VorteilEntity(Vorteil vorteil) {
        id = vorteil.id();
        vorteilsseiteId = vorteil.vorteilsseiteId();
        art = vorteil.art();
        titel = vorteil.titel();
        kurztext = vorteil.kurztext();
        zielgruppe = vorteil.zielgruppe();
        hinweisPartnerin = vorteil.hinweisPartnerin();
        hinweisAnderswo = vorteil.hinweisAnderswo();
        gueltigBis = vorteil.gueltigBis();
        position = vorteil.position();
    }

    Vorteil alsDomain() {
        return new Vorteil(
                id, vorteilsseiteId, art, titel, kurztext, zielgruppe,
                hinweisPartnerin, hinweisAnderswo, gueltigBis, position);
    }
}
