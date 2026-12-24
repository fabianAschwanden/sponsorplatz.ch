package ch.sponsorplatz.lead.adapter.out.persistenz;

import ch.sponsorplatz.lead.domain.Lead;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "einwilligung")
public class LeadEinwilligungEntity {

    @Id
    private UUID id;

    @Column(name = "bezug_art", nullable = false, length = 40)
    private String bezugArt;

    @Column(name = "bezug_id", nullable = false)
    private UUID bezugId;

    @Column(name = "zweck", nullable = false, length = 50)
    private String zweck;

    @Column(name = "wortlaut", nullable = false, columnDefinition = "TEXT")
    private String wortlaut;

    @Column(name = "zeitpunkt", nullable = false)
    private java.time.Instant zeitpunkt;

    protected LeadEinwilligungEntity() {
    }

    LeadEinwilligungEntity(UUID id, Lead lead) {
        this.id = id;
        bezugArt = "LEAD";
        bezugId = lead.id();
        zweck = lead.einwilligung().zweck();
        wortlaut = lead.einwilligung().wortlaut();
        zeitpunkt = lead.einwilligung().zeitpunkt();
    }
}
