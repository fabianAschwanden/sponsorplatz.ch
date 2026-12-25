package ch.sponsorplatz.anlass.adapter.out;

import ch.sponsorplatz.anlass.application.AnlassEngagement;
import ch.sponsorplatz.anlass.application.AnlassEngagementPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class AnlassEngagementAdapter implements AnlassEngagementPort {

    private static final String OEFFENTLICHE_ENGAGEMENTS = """
            select e.id, s.id as sponsor_id, s.name as sponsor_name
              from engagement e
              join organisation v on v.id = e.verein_org_id
              join organisation s on s.id = e.sponsor_org_id
             where e.verein_org_id = ?
               and e.status = 'ZUGESAGT'
               and e.veroeffentlicht = true
               and v.status in ('VERIFIED', 'ACTIVE')
               and s.status in ('VERIFIED', 'ACTIVE')
             order by s.name, e.id
            """;

    private final JdbcTemplate jdbc;

    public AnlassEngagementAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<AnlassEngagement> findeFuerVerein(UUID vereinId) {
        return jdbc.query(OEFFENTLICHE_ENGAGEMENTS, this::engagement, vereinId);
    }

    @Override
    public Optional<AnlassEngagement> findeNachIdFuerVerein(UUID engagementId, UUID vereinId) {
        return jdbc.query("""
                select e.id, s.id as sponsor_id, s.name as sponsor_name
                  from engagement e
                  join organisation v on v.id = e.verein_org_id
                  join organisation s on s.id = e.sponsor_org_id
                 where e.id = ? and e.verein_org_id = ?
                   and e.status = 'ZUGESAGT'
                   and e.veroeffentlicht = true
                   and v.status in ('VERIFIED', 'ACTIVE')
                   and s.status in ('VERIFIED', 'ACTIVE')
                """, this::engagement, engagementId, vereinId).stream().findFirst();
    }

    private AnlassEngagement engagement(java.sql.ResultSet result, int row) throws java.sql.SQLException {
        return new AnlassEngagement(
                result.getObject("id", UUID.class),
                result.getObject("sponsor_id", UUID.class),
                result.getString("sponsor_name"));
    }
}
