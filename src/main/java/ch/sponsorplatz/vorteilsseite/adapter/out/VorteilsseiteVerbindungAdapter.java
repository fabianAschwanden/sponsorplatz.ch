package ch.sponsorplatz.vorteilsseite.adapter.out;

import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteVereinView;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteVerbindungPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class VorteilsseiteVerbindungAdapter implements VorteilsseiteVerbindungPort {

    private static final String VERBUNDENE_VEREINE = """
            select distinct o.id, o.name, o.slug
              from organisation o
             where o.typ = 'VEREIN'
               and o.status in ('VERIFIED', 'ACTIVE')
               and (
                   exists (
                       select 1
                         from sponsoring_anfrage a
                        where a.status = 'ANGENOMMEN'
                          and ((a.anfragender_org_id = ? and a.empfaenger_org_id = o.id)
                            or (a.empfaenger_org_id = ? and a.anfragender_org_id = o.id))
                   )
                   or exists (
                       select 1
                         from vertrag v
                        where v.org_id = o.id
                          and v.sponsor_org_id = ?
                          and v.status in ('ENTWURF', 'UNTERZEICHNET')
                   )
               )
             order by o.name
            """;

    private static final String IST_VERBUNDEN = """
            select count(*)
              from organisation o
             where o.id = ?
               and o.typ = 'VEREIN'
               and o.status in ('VERIFIED', 'ACTIVE')
               and (
                   exists (
                       select 1
                         from sponsoring_anfrage a
                        where a.status = 'ANGENOMMEN'
                          and ((a.anfragender_org_id = ? and a.empfaenger_org_id = o.id)
                            or (a.empfaenger_org_id = ? and a.anfragender_org_id = o.id))
                   )
                   or exists (
                       select 1
                         from vertrag v
                        where v.org_id = o.id
                          and v.sponsor_org_id = ?
                          and v.status in ('ENTWURF', 'UNTERZEICHNET')
                   )
               )
            """;

    private final JdbcTemplate jdbc;

    public VorteilsseiteVerbindungAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<VorteilsseiteVereinView> findeVerbundeneVereine(UUID partnerId) {
        return jdbc.query(VERBUNDENE_VEREINE,
                (result, row) -> new VorteilsseiteVereinView(
                        result.getObject("id", UUID.class),
                        result.getString("name"),
                        result.getString("slug")),
                partnerId, partnerId, partnerId);
    }

    @Override
    public boolean istVerbunden(UUID partnerId, UUID vereinId) {
        Integer anzahl = jdbc.queryForObject(
                IST_VERBUNDEN, Integer.class, vereinId, partnerId, partnerId, partnerId);
        return anzahl != null && anzahl > 0;
    }
}
