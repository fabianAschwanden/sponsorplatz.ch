package ch.sponsorplatz.gegenleistung.adapter.out.persistenz;

import ch.sponsorplatz.gegenleistung.domain.GegenleistungTyp;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "gegenleistung_typ")
public class GegenleistungTypEntity {

    @Id
    @Column(name = "code", nullable = false, length = 40)
    private String code;

    @Column(name = "aktiv", nullable = false)
    private boolean aktiv;

    @Column(name = "position", nullable = false)
    private int position;

    protected GegenleistungTypEntity() {
    }

    public GegenleistungTyp zuDomain() {
        return new GegenleistungTyp(code, aktiv, position);
    }

    public String getCode() {
        return code;
    }

    public boolean isAktiv() {
        return aktiv;
    }
}
