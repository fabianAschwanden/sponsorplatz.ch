package ch.sponsorplatz.vorteilsseite.adapter.out.persistenz;

import ch.sponsorplatz.vorteilsseite.domain.Partnerbetrieb;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "partnerbetrieb")
public class PartnerbetriebEntity {

    @Id
    private UUID id;

    @Column(name = "vorteilsseite_id", nullable = false)
    private UUID vorteilsseiteId;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "ort", nullable = false, length = 120)
    private String ort;

    @Column(name = "vorteil", nullable = false, length = 500)
    private String vorteil;

    @Column(name = "link", length = 2048)
    private String link;

    @Column(name = "organisation_id")
    private UUID organisationId;

    protected PartnerbetriebEntity() {
    }

    PartnerbetriebEntity(Partnerbetrieb partnerbetrieb) {
        id = partnerbetrieb.id();
        vorteilsseiteId = partnerbetrieb.vorteilsseiteId();
        name = partnerbetrieb.name();
        ort = partnerbetrieb.ort();
        vorteil = partnerbetrieb.vorteil();
        link = partnerbetrieb.link();
        organisationId = partnerbetrieb.organisationId();
    }

    Partnerbetrieb alsDomain() {
        return new Partnerbetrieb(id, vorteilsseiteId, name, ort, vorteil, link, organisationId);
    }
}
