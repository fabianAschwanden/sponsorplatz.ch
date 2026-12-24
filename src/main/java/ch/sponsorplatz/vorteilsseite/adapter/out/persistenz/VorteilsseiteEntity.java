package ch.sponsorplatz.vorteilsseite.adapter.out.persistenz;

import ch.sponsorplatz.vorteilsseite.domain.Kurzlink;
import ch.sponsorplatz.vorteilsseite.domain.Vorteil;
import ch.sponsorplatz.vorteilsseite.domain.Vorteilsseite;
import ch.sponsorplatz.vorteilsseite.domain.VorteilsseiteStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "vorteilsseite")
public class VorteilsseiteEntity {

    @Id
    private UUID id;

    @Column(name = "verein_id", nullable = false)
    private UUID vereinId;

    @Column(name = "partner_id", nullable = false)
    private UUID partnerId;

    @Column(name = "kurzlink", nullable = false, unique = true, length = 8)
    private String kurzlink;

    @Column(name = "partnerin_mit_namen", nullable = false)
    private boolean partnerinMitNamen;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private VorteilsseiteStatus status;

    @Column(name = "freigabe_verein_am")
    private Instant freigabeVereinAm;

    @Column(name = "freigabe_partner_am")
    private Instant freigabePartnerAm;

    @Column(name = "einloesen_schritte", columnDefinition = "TEXT")
    private String einloesenSchritte;

    protected VorteilsseiteEntity() {
    }

    UUID id() {
        return id;
    }

    VorteilsseiteEntity(Vorteilsseite seite) {
        id = seite.id();
        vereinId = seite.vereinId();
        partnerId = seite.partnerId();
        kurzlink = seite.kurzlink().wert();
        partnerinMitNamen = seite.partnerinMitNamen();
        status = seite.status();
        freigabeVereinAm = seite.freigabeVereinAm();
        freigabePartnerAm = seite.freigabePartnerAm();
        einloesenSchritte = seite.einloesenSchritte();
    }

    Vorteilsseite alsDomain(java.util.List<Vorteil> vorteile) {
        return new Vorteilsseite(
                id, vereinId, partnerId, new Kurzlink(kurzlink), partnerinMitNamen,
                status, freigabeVereinAm, freigabePartnerAm, einloesenSchritte, vorteile);
    }
}
