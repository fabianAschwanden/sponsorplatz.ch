package ch.sponsorplatz.gegenleistung.adapter.out.persistenz;

import ch.sponsorplatz.gegenleistung.domain.Gegenleistung;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "gegenleistung")
public class GegenleistungEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "paket_id", nullable = false, updatable = false)
    private UUID paketId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "typ_code", nullable = false)
    private GegenleistungTypEntity typ;

    @Column(name = "reichweite_personen", nullable = false)
    private int reichweitePersonen;

    @Column(name = "reichweite_text", length = 200)
    private String reichweiteText;

    @Column(name = "verfuegbarkeit", nullable = false, length = 200)
    private String verfuegbarkeit;

    @Column(name = "position", nullable = false)
    private int position;

    protected GegenleistungEntity() {
    }

    GegenleistungEntity(UUID paketId, GegenleistungTypEntity typ, Gegenleistung gegenleistung) {
        this.paketId = paketId;
        this.typ = typ;
        this.reichweitePersonen = gegenleistung.reichweitePersonen();
        this.reichweiteText = gegenleistung.reichweiteText();
        this.verfuegbarkeit = gegenleistung.verfuegbarkeit();
        this.position = gegenleistung.position();
    }

    public Gegenleistung zuDomain() {
        return new Gegenleistung(typ.zuDomain(), reichweitePersonen, reichweiteText, verfuegbarkeit, position);
    }

    public UUID getPaketId() {
        return paketId;
    }
}
